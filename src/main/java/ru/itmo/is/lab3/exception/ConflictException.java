package ru.itmo.is.lab3.exception;

import java.util.List;

public class ConflictException extends BusinessException {

    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String message, Throwable cause) {
        super(List.of(message), cause);
    }
}
