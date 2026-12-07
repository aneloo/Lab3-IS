package ru.itmo.is.lab3.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import ru.itmo.is.lab3.domain.FileState;
import ru.itmo.is.lab3.domain.ImportStatus;

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "bc_import_operation")
public class ImportOperation implements Serializable {

    public static final int MAX_ERROR_LENGTH = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @NotNull
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private AppUser user;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ImportStatus status;

    @Size(max = 255)
    @Column(name = "file_name", length = 255)
    private String fileName;

    @NotNull
    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @PositiveOrZero
    @Column(name = "added_count")
    private Integer addedCount;

    @Size(max = MAX_ERROR_LENGTH)
    @Column(name = "error_message", length = MAX_ERROR_LENGTH)
    private String errorMessage;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "file_state", nullable = false, length = 16)
    private FileState fileState;

    public ImportOperation() {
    }

    public ImportOperation(AppUser user, String fileName) {
        this.user = user;
        this.fileName = fileName;
        this.status = ImportStatus.IN_PROGRESS;
        this.fileState = FileState.PENDING;
        this.startedAt = LocalDateTime.now();
    }

    public void markSuccess(int added) {
        this.status = ImportStatus.SUCCESS;
        this.addedCount = added;
        this.errorMessage = null;
        this.finishedAt = LocalDateTime.now();
    }

    public void markFileStored() {
        this.fileState = FileState.STORED;
    }

    public void markFileAbsent() {
        this.fileState = FileState.ABSENT;
    }

    public void markFailed(String error, boolean fileDiscarded) {
        if (fileDiscarded) {
            this.fileState = FileState.ABSENT;
        }
        this.status = ImportStatus.FAILED;
        this.addedCount = null;
        this.errorMessage = error == null || error.length() <= MAX_ERROR_LENGTH
                ? error : error.substring(0, MAX_ERROR_LENGTH - 1) + "…";
        this.finishedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public ImportStatus getStatus() { return status; }
    public String getFileName() { return fileName; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public Integer getAddedCount() { return addedCount; }
    public String getErrorMessage() { return errorMessage; }
    public FileState getFileState() { return fileState; }
}
