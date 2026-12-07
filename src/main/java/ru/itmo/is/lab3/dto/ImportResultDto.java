package ru.itmo.is.lab3.dto;

import ru.itmo.is.lab3.domain.ImportStatus;

import java.io.Serializable;
import java.util.List;

public record ImportResultDto(long operationId,
                              ImportStatus status,
                              Integer addedCount,
                              ImportErrorType errorType,
                              List<String> errors) implements Serializable {

    public static ImportResultDto success(long operationId, int added) {
        return new ImportResultDto(operationId, ImportStatus.SUCCESS, added, null, List.of());
    }

    public static ImportResultDto failed(long operationId, ImportErrorType type, List<String> errors) {
        return new ImportResultDto(operationId, ImportStatus.FAILED, null, type, List.copyOf(errors));
    }

    public boolean isSuccess() {
        return status == ImportStatus.SUCCESS;
    }
}
