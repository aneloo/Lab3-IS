package ru.itmo.is.lab3.transaction;

import jakarta.ejb.ApplicationException;

@ApplicationException(rollback = true)
public class RetryableConflictException extends RuntimeException {

    public RetryableConflictException(Throwable cause) {
        super("Конфликт параллельных транзакций", cause);
    }
}
