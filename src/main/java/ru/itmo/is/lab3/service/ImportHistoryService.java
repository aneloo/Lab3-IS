package ru.itmo.is.lab3.service;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.cache.LogCacheStatistics;
import ru.itmo.is.lab3.domain.FileState;
import ru.itmo.is.lab3.domain.ImportStatus;
import ru.itmo.is.lab3.dto.ImportOperationDto;
import ru.itmo.is.lab3.event.ChangeEvent;
import ru.itmo.is.lab3.exception.ConflictException;
import ru.itmo.is.lab3.exception.ForbiddenException;
import ru.itmo.is.lab3.exception.NotFoundException;
import ru.itmo.is.lab3.exception.TranslatePersistenceErrors;
import ru.itmo.is.lab3.mapper.ImportOperationMapper;
import ru.itmo.is.lab3.model.AppUser;
import ru.itmo.is.lab3.model.ImportOperation;
import ru.itmo.is.lab3.repository.ImportOperationRepository;
import ru.itmo.is.lab3.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Stateless
@TranslatePersistenceErrors
@LogCacheStatistics
public class ImportHistoryService {

    @Inject
    private ImportOperationRepository operations;

    @Inject
    private UserRepository users;

    @Inject
    private ImportOperationMapper mapper;

    @Inject
    private Event<ChangeEvent> changes;

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public long start(String actor, String fileName) {
        ImportOperation operation = new ImportOperation(requireUser(actor), fileName);
        operations.persist(operation);
        changes.fire(ChangeEvent.importOperation(ChangeEvent.Type.IMPORT_STARTED, operation.getId(), null, actor));
        return operation.getId();
    }

    @TransactionAttribute(TransactionAttributeType.MANDATORY)
    public void markSuccess(long operationId, int added, String actor) {
        ImportOperation operation = lock(operationId);
        if (operation.getStatus() != ImportStatus.IN_PROGRESS) {
            throw new ConflictException("Операция импорта #" + operationId + " уже завершена со статусом "
                    + operation.getStatus());
        }
        operation.markSuccess(added);
        changes.fire(ChangeEvent.importOperation(ChangeEvent.Type.IMPORT_SUCCEEDED, operationId, added, actor));
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void markFileStored(long operationId) {
        ImportOperation operation = lock(operationId);
        if (operation.getStatus() == ImportStatus.SUCCESS && operation.getFileState() == FileState.PENDING) {
            operation.markFileStored();
            changes.fire(ChangeEvent.importOperation(ChangeEvent.Type.IMPORT_FILE_STORED, operationId, null,
                    operation.getUser().getUsername()));
        }
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void markFileDiscarded(long operationId) {
        ImportOperation operation = lock(operationId);
        if (operation.getStatus() == ImportStatus.FAILED && operation.getFileState() == FileState.PENDING) {
            operation.markFileAbsent();
        }
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void markFailed(long operationId, String error, String actor, boolean fileDiscarded) {
        ImportOperation operation = lock(operationId);
        if (operation.getStatus() == ImportStatus.SUCCESS) {
            return;
        }
        operation.markFailed(error, fileDiscarded);
        changes.fire(ChangeEvent.importOperation(ChangeEvent.Type.IMPORT_FAILED, operationId, null, actor));
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public boolean abandon(long operationId, String reason) {
        ImportOperation operation = lock(operationId);
        if (operation.getStatus() != ImportStatus.IN_PROGRESS) {
            return false;
        }
        operation.markFailed(reason, false);
        changes.fire(ChangeEvent.importOperation(ChangeEvent.Type.IMPORT_FAILED, operationId, null,
                operation.getUser().getUsername()));
        return true;
    }

    public Optional<ImportOperationDto> find(long operationId) {
        return operations.findById(operationId).map(mapper::toDto);
    }

    public List<Long> findPendingFileIds(LocalDateTime startedBefore) {
        return operations.findPendingFileIds(startedBefore);
    }

    public ImportOperationDto requireDownloadable(long operationId, String actor) {
        AppUser user = requireUser(actor);
        ImportOperation operation = operations.findById(operationId)
                .filter(o -> user.isAdmin() || o.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new NotFoundException("Операция импорта #" + operationId + " не найдена"));
        ImportOperationDto dto = mapper.toDto(operation);
        if (!dto.fileAvailable()) {
            throw new NotFoundException("У операции импорта #" + operationId + " нет сохранённого файла");
        }
        return dto;
    }

    public List<ImportOperationDto> findPage(String actor, int first, int pageSize) {
        return mapper.toDtoList(operations.findPage(visibleUserId(actor), first, pageSize));
    }

    public long count(String actor) {
        return operations.count(visibleUserId(actor));
    }

    private ImportOperation lock(long operationId) {
        return operations.findByIdForUpdate(operationId)
                .orElseThrow(() -> new NotFoundException("Операция импорта #" + operationId + " не найдена"));
    }

    private Long visibleUserId(String actor) {
        AppUser user = requireUser(actor);
        return user.isAdmin() ? null : user.getId();
    }

    private AppUser requireUser(String actor) {
        return users.findByUsername(actor == null ? "" : actor)
                .orElseThrow(() -> new ForbiddenException("Пользователь не найден, войдите заново"));
    }
}
