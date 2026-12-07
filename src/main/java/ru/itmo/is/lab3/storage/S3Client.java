package ru.itmo.is.lab3.storage;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

public class S3Client {

    private static final DateTimeFormatter AMZ_DATE = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final String ALGORITHM = "AWS4-HMAC-SHA256";
    private static final byte[] EMPTY = new byte[0];

    private final URI endpoint;
    private final String region;
    private final String accessKey;
    private final String secretKey;
    private final Duration timeout;
    private final HttpClient http;

    public S3Client(String endpoint, String region, String accessKey, String secretKey, Duration timeout) {
        this.endpoint = URI.create(endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint);
        this.region = region;
        this.accessKey = accessKey;
        this.secretKey = secretKey;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(timeout).proxy(HttpClient.Builder.NO_PROXY).build();
    }

    public boolean bucketExists(String bucket) {
        return send("HEAD", "/" + bucket, EMPTY, Map.of(), 200, 404).statusCode() == 200;
    }

    public void createBucket(String bucket) {
        send("PUT", "/" + bucket, EMPTY, Map.of(), 200, 409);
    }

    public void put(String bucket, String key, byte[] content, String contentType) {
        send("PUT", path(bucket, key), content, Map.of("content-type", contentType), 200);
    }

    public byte[] get(String bucket, String key) {
        HttpResponse<byte[]> response = send("GET", path(bucket, key), EMPTY, Map.of(), 200, 404);
        return response.statusCode() == 200 ? response.body() : null;
    }

    public boolean exists(String bucket, String key) {
        return send("HEAD", path(bucket, key), EMPTY, Map.of(), 200, 404).statusCode() == 200;
    }

    public boolean copy(String bucket, String sourceKey, String targetKey) {
        HttpResponse<byte[]> response = send("PUT", path(bucket, targetKey), EMPTY,
                Map.of("x-amz-copy-source", path(bucket, sourceKey)), 200, 404);
        if (response.statusCode() == 200 && new String(response.body(), StandardCharsets.UTF_8).contains("<Error>")) {
            throw new StorageException("MinIO не скопировал объект " + sourceKey);
        }
        return response.statusCode() == 200;
    }

    public void delete(String bucket, String key) {
        send("DELETE", path(bucket, key), EMPTY, Map.of(), 204, 200, 404);
    }

    private HttpResponse<byte[]> send(String method, String path, byte[] body, Map<String, String> extraHeaders,
                                      int... expected) {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        String amzDate = AMZ_DATE.format(now);
        String date = amzDate.substring(0, 8);
        String payloadHash = hex(sha256(body));

        TreeMap<String, String> signed = new TreeMap<>(extraHeaders);
        signed.put("host", endpoint.getRawAuthority());
        signed.put("x-amz-content-sha256", payloadHash);
        signed.put("x-amz-date", amzDate);

        StringBuilder canonicalHeaders = new StringBuilder();
        signed.forEach((name, value) -> canonicalHeaders.append(name).append(':').append(value.trim()).append('\n'));
        String signedHeaders = String.join(";", signed.keySet());
        String canonicalRequest = method + '\n' + path + "\n\n" + canonicalHeaders + '\n' + signedHeaders + '\n' + payloadHash;
        String scope = date + '/' + region + "/s3/aws4_request";
        String stringToSign = ALGORITHM + '\n' + amzDate + '\n' + scope + '\n'
                + hex(sha256(canonicalRequest.getBytes(StandardCharsets.UTF_8)));
        byte[] key = hmac(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), date);
        key = hmac(key, region);
        key = hmac(key, "s3");
        key = hmac(key, "aws4_request");
        String signature = hex(hmac(key, stringToSign));

        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(endpoint + path))
                .timeout(timeout)
                .method(method, body.length == 0 ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(body))
                .header("Authorization", ALGORITHM + " Credential=" + accessKey + '/' + scope
                        + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature);
        signed.forEach((name, value) -> {
            if (!name.equals("host")) {
                request.header(name, value);
            }
        });
        HttpResponse<byte[]> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new StorageException("MinIO недоступен (" + endpoint + "): " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StorageException("Запрос к MinIO прерван", e);
        }
        for (int status : expected) {
            if (response.statusCode() == status) {
                return response;
            }
        }
        throw new StorageException("MinIO ответил " + response.statusCode() + " на " + method + ' ' + path);
    }

    private static String path(String bucket, String key) {
        StringBuilder path = new StringBuilder("/").append(bucket);
        for (String segment : key.split("/")) {
            path.append('/').append(URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return path.toString();
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }
}
