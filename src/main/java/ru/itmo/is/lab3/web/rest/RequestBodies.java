package ru.itmo.is.lab3.web.rest;

import ru.itmo.is.lab3.exception.ValidationException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

final class RequestBodies {

    private static final int MAX_JSON_BODY = 64 * 1024;

    private RequestBodies() {
    }

    static String readUtf8(InputStream in) {
        return new String(readLimited(in, MAX_JSON_BODY), StandardCharsets.UTF_8);
    }

    static byte[] readLimited(InputStream in, int maxBytes) {
        if (in == null) {
            return new byte[0];
        }
        try (in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new ValidationException("Тело запроса больше допустимых " + maxBytes + " байт");
                }
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось прочитать тело запроса", e);
        }
    }
}
