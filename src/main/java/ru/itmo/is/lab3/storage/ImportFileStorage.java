package ru.itmo.is.lab3.storage;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.config.AppSettings;

import java.time.Duration;

@ApplicationScoped
public class ImportFileStorage {

    private static final String STAGING = "staging/";
    private static final String COMMITTED = "imports/";
    private static final String CONTENT_TYPE = "application/json";

    @Inject
    private AppSettings settings;

    private volatile S3Client client;
    private volatile String clientConfig;
    private volatile boolean bucketReady;

    public void prepare(long operationId, byte[] content) {
        S3Client s3 = client();
        s3.put(bucket(), stagingKey(operationId), content, CONTENT_TYPE);
    }

    public void commit(long operationId) {
        S3Client s3 = client();
        if (s3.copy(bucket(), stagingKey(operationId), committedKey(operationId))) {
            s3.delete(bucket(), stagingKey(operationId));
            return;
        }
        if (!s3.exists(bucket(), committedKey(operationId))) {
            throw new StorageException("В MinIO нет подготовленного файла импорта #" + operationId);
        }
    }

    public void rollback(long operationId) {
        client().delete(bucket(), stagingKey(operationId));
    }

    public byte[] read(long operationId) {
        byte[] content = client().get(bucket(), committedKey(operationId));
        if (content == null) {
            throw new StorageException("В MinIO нет файла импорта #" + operationId);
        }
        return content;
    }

    public String describe() {
        return settings.s3Endpoint() + "/" + bucket();
    }

    static String stagingKey(long operationId) {
        return STAGING + fileName(operationId);
    }

    static String committedKey(long operationId) {
        return COMMITTED + fileName(operationId);
    }

    private static String fileName(long operationId) {
        return "import-" + operationId + ".json";
    }

    private String bucket() {
        return settings.s3Bucket();
    }

    private S3Client client() {
        String config = String.join("|", settings.s3Endpoint(), settings.s3Region(), settings.s3AccessKey(),
                settings.s3SecretKey(), bucket(), String.valueOf(settings.s3TimeoutMillis()));
        S3Client current = client;
        if (current == null || !config.equals(clientConfig)) {
            current = new S3Client(settings.s3Endpoint(), settings.s3Region(), settings.s3AccessKey(),
                    settings.s3SecretKey(), Duration.ofMillis(settings.s3TimeoutMillis()));
            client = current;
            clientConfig = config;
            bucketReady = false;
        }
        if (!bucketReady) {
            if (!current.bucketExists(bucket())) {
                current.createBucket(bucket());
            }
            bucketReady = true;
        }
        return current;
    }
}
