package ru.itmo.is.lab3.exception;

public class ServiceBusyException extends BusinessException {

    public ServiceBusyException(String message) {
        super(message);
    }
}
