package ru.itmo.is.lab3.dto;

public enum ImportErrorType {
    VALIDATION,
    UNIQUENESS,
    CONFLICT,
    BUSY,
    UNAVAILABLE,
    INTERNAL
}
