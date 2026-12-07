package ru.itmo.is.lab3.config;

import jakarta.enterprise.context.ApplicationScoped;
import ru.itmo.is.lab3.transaction.IsolationLevel;

import java.util.Locale;
import java.util.logging.Logger;

@ApplicationScoped
public class AppSettings {

    public static final String UNIQUE_ISOLATION = "bookcreatures.tx.unique-isolation";
    public static final String MAX_ATTEMPTS = "bookcreatures.tx.max-attempts";
    public static final String RACE_DELAY_MS = "bookcreatures.debug.race-delay-ms";
    public static final String IMPORT_MAX_BYTES = "bookcreatures.import.max-bytes";
    public static final String IMPORT_MAX_RECORDS = "bookcreatures.import.max-records";
    public static final String RECOVERY_GRACE_SECONDS = "bookcreatures.import.recovery-grace-seconds";
    public static final String S3_ENDPOINT = "bookcreatures.s3.endpoint";
    public static final String S3_REGION = "bookcreatures.s3.region";
    public static final String S3_ACCESS_KEY = "bookcreatures.s3.access-key";
    public static final String S3_SECRET_KEY = "bookcreatures.s3.secret-key";
    public static final String S3_BUCKET = "bookcreatures.s3.bucket";
    public static final String S3_TIMEOUT_MS = "bookcreatures.s3.timeout-ms";

    private static final Logger LOG = Logger.getLogger(AppSettings.class.getName());

    public IsolationLevel uniqueCheckIsolation() {
        String raw = System.getProperty(UNIQUE_ISOLATION);
        if (raw == null || raw.isBlank()) {
            return IsolationLevel.SERIALIZABLE;
        }
        try {
            return IsolationLevel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            LOG.warning("Неизвестный уровень изоляции " + UNIQUE_ISOLATION + "=" + raw + ", используется SERIALIZABLE");
            return IsolationLevel.SERIALIZABLE;
        }
    }

    public int maxAttempts() {
        return intProperty(MAX_ATTEMPTS, 10, 1, 100);
    }

    public int raceDelayMillis() {
        return intProperty(RACE_DELAY_MS, 0, 0, 10_000);
    }

    public int importMaxBytes() {
        return intProperty(IMPORT_MAX_BYTES, 5 * 1024 * 1024, 1024, 100 * 1024 * 1024);
    }

    public int importMaxRecords() {
        return intProperty(IMPORT_MAX_RECORDS, 10_000, 1, 1_000_000);
    }

    public int recoveryGraceSeconds() {
        return intProperty(RECOVERY_GRACE_SECONDS, 60, 5, 86_400);
    }

    public String s3Endpoint() {
        return stringProperty(S3_ENDPOINT, "http://localhost:9000");
    }

    public String s3Region() {
        return stringProperty(S3_REGION, "us-east-1");
    }

    public String s3AccessKey() {
        return stringProperty(S3_ACCESS_KEY, "minioadmin");
    }

    public String s3SecretKey() {
        return stringProperty(S3_SECRET_KEY, "minioadmin");
    }

    public String s3Bucket() {
        return stringProperty(S3_BUCKET, "bookcreatures-imports");
    }

    public int s3TimeoutMillis() {
        return intProperty(S3_TIMEOUT_MS, 5_000, 500, 60_000);
    }

    private static String stringProperty(String name, String def) {
        String raw = System.getProperty(name);
        return raw == null || raw.isBlank() ? def : raw.trim();
    }

    private static int intProperty(String name, int def, int min, int max) {
        String raw = System.getProperty(name);
        if (raw == null || raw.isBlank()) {
            return def;
        }
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(raw.trim())));
        } catch (NumberFormatException e) {
            LOG.warning("Некорректное значение " + name + "=" + raw + ", используется " + def);
            return def;
        }
    }
}
