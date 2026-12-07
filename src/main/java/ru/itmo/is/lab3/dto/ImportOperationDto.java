package ru.itmo.is.lab3.dto;

import ru.itmo.is.lab3.domain.FileState;
import ru.itmo.is.lab3.domain.ImportStatus;

import java.io.Serializable;
import java.time.LocalDateTime;

public record ImportOperationDto(Long id,
                                 ImportStatus status,
                                 String username,
                                 String fileName,
                                 LocalDateTime startedAt,
                                 LocalDateTime finishedAt,
                                 Integer addedCount,
                                 String errorMessage,
                                 FileState fileState) implements Serializable {

    public boolean fileAvailable() {
        return status == ImportStatus.SUCCESS && fileState != FileState.ABSENT;
    }
}
