package ru.itmo.is.lab3.exception;

import java.util.List;

public class ServiceUnavailableException extends BusinessException {

    public ServiceUnavailableException(String message) {
        super(message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(List.of(message), cause);
    }
}
