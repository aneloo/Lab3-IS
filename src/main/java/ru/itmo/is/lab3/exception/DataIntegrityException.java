package ru.itmo.is.lab3.exception;

import java.util.List;

public class DataIntegrityException extends BusinessException {

    public DataIntegrityException(String message, Throwable cause) {
        super(List.of(message), cause);
    }
}
