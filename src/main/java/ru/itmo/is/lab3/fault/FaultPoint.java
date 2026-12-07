package ru.itmo.is.lab3.fault;

public enum FaultPoint {
    NONE,
    AFTER_STORAGE_PREPARE,
    BEFORE_DB_COMMIT,
    AFTER_DB_COMMIT,
    DATABASE_DOWN,
    DATABASE_DOWN_AFTER_STORAGE_PREPARE
}
