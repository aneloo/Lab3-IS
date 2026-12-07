package ru.itmo.is.lab3.exception;

import java.util.List;

public class UniquenessException extends BusinessException {

    public UniquenessException(List<String> messages) {
        super(messages);
    }
}
