package ru.itmo.is.lab3.service;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.cache.LogCacheStatistics;
import ru.itmo.is.lab3.config.AppSettings;
import ru.itmo.is.lab3.domain.FileState;
import ru.itmo.is.lab3.dto.BookCreatureDto;
import ru.itmo.is.lab3.dto.CreatureRequest;
import ru.itmo.is.lab3.dto.ImportErrorType;
import ru.itmo.is.lab3.dto.ImportOperationDto;
import ru.itmo.is.lab3.dto.ImportResultDto;
import ru.itmo.is.lab3.dto.StoredFileDto;
import ru.itmo.is.lab3.exception.BusinessException;
import ru.itmo.is.lab3.exception.ConflictException;
import ru.itmo.is.lab3.exception.DataIntegrityException;
import ru.itmo.is.lab3.exception.ServiceBusyException;
import ru.itmo.is.lab3.exception.ServiceUnavailableException;
import ru.itmo.is.lab3.exception.TranslatePersistenceErrors;
import ru.itmo.is.lab3.exception.UniquenessException;
import ru.itmo.is.lab3.exception.ValidationException;
import ru.itmo.is.lab3.fault.FaultInjection;
import ru.itmo.is.lab3.fault.FaultPoint;
import ru.itmo.is.lab3.model.BookCreature;
import ru.itmo.is.lab3.parser.CreatureJsonParser;
import ru.itmo.is.lab3.repository.BookCreatureRepository;
import ru.itmo.is.lab3.storage.ImportFileStorage;
import ru.itmo.is.lab3.storage.StorageException;
import ru.itmo.is.lab3.transaction.TransactionFailures;
import ru.itmo.is.lab3.transaction.TransactionRunner;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Stateless
@TranslatePersistenceErrors
@LogCacheStatistics
public class ImportService {

    private static final Logger LOG = Logger.getLogger(ImportService.class.getName());

    @Inject
    private CreatureJsonParser parser;

    @Inject
    private CreatureFactory factory;

    @Inject
    private CreatureValidator validator;

    @Inject
    private UniquenessService uniqueness;

    @Inject
    private RelatedObjectResolver resolver;

    @Inject
    private BookCreatureRepository creatures;

    @Inject
    private ImportHistoryService history;

    @Inject
    private TransactionRunner tx;

    @Inject
    private AppSettings settings;

    @Inject
    private ImportFileStorage storage;

    @Inject
    private ImportRecoveryService recovery;

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public ImportResultDto importFile(String fileName, byte[] content, String actor) {
        long operationId = history.start(actor, cleanFileName(fileName));
        boolean committed = false;
        try {
            if (content != null && content.length > settings.importMaxBytes()) {
                throw new ValidationException("Размер файла " + content.length + " байт превышает допустимые "
                        + settings.importMaxBytes() + " байт");
            }
            List<BookCreatureDto> records = parser.parseFile(content, settings.importMaxRecords());
            prepareFile(operationId, content);
            FaultInjection.check(FaultPoint.AFTER_STORAGE_PREPARE);
            FaultInjection.check(FaultPoint.DATABASE_DOWN_AFTER_STORAGE_PREPARE);
            int added = tx.uniqueCheckedWrite(() -> writeAll(records, operationId, actor));
            committed = true;
            commitFile(operationId);
            return ImportResultDto.success(operationId, added);
        } catch (RuntimeException e) {
            if (committed) {
                throw e;
            }
            BusinessException failure = asBusinessFailure(e);
            if (failure == null) {
                LOG.log(Level.SEVERE, "Импорт #" + operationId + " прерван непредвиденной ошибкой", e);
                List<String> errors = List.of("Внутренняя ошибка сервера: " + rootMessage(e)
                        + ". Объекты не добавлены, файл в MinIO не сохранён");
                abort(operationId, errors.get(0), actor);
                return ImportResultDto.failed(operationId, ImportErrorType.INTERNAL, errors);
            }
            abort(operationId, String.join("\n", failure.getMessages()), actor);
            return ImportResultDto.failed(operationId, errorType(failure), failure.getMessages());
        }
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public StoredFileDto downloadFile(long operationId, String actor) {
        ImportOperationDto operation = history.requireDownloadable(operationId, actor);
        if (operation.fileState() == FileState.PENDING) {
            recovery.recover(operationId);
        }
        try {
            String name = operation.fileName() == null ? "import-" + operationId + ".json" : operation.fileName();
            return new StoredFileDto(name, storage.read(operationId));
        } catch (StorageException e) {
            throw new ServiceUnavailableException("Файловое хранилище недоступно, повторите позже", e);
        }
    }

    private void prepareFile(long operationId, byte[] content) {
        try {
            storage.prepare(operationId, content);
        } catch (StorageException e) {
            throw new ServiceUnavailableException("Файловое хранилище MinIO недоступно: файл не сохранён, "
                    + "объекты не добавлены", e);
        }
    }

    private void commitFile(long operationId) {
        try {
            FaultInjection.check(FaultPoint.AFTER_DB_COMMIT);
            storage.commit(operationId);
            history.markFileStored(operationId);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Импорт #" + operationId + " зафиксирован в БД, файл будет зафиксирован "
                    + "в MinIO при восстановлении: " + e.getMessage());
        }
    }

    private void abort(long operationId, String error, String actor) {
        boolean discarded = false;
        try {
            storage.rollback(operationId);
            discarded = true;
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Не удалось удалить подготовленный файл импорта #" + operationId
                    + ", он будет удалён при восстановлении: " + e.getMessage());
        }
        try {
            history.markFailed(operationId, error, actor, discarded);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Не удалось записать отказ импорта #" + operationId
                    + ", операция будет завершена при восстановлении: " + e.getMessage());
        }
    }

    private int writeAll(List<BookCreatureDto> records, long operationId, String actor) {
        LocalDateTime now = LocalDateTime.now();
        List<BookCreature> candidates = new ArrayList<>(records.size());
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < records.size(); i++) {
            BookCreature creature = factory.create(CreatureRequest.withNewObjects(records.get(i)), now);
            String prefix = UniquenessService.recordPrefix(i);
            validator.describeViolations(creature).forEach(message -> errors.add(prefix + message));
            candidates.add(creature);
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(limit(errors));
        }
        List<String> duplicates = uniqueness.findViolations(candidates);
        if (!duplicates.isEmpty()) {
            throw new UniquenessException(limit(duplicates));
        }
        uniqueness.pauseForRaceDemo();

        for (BookCreature creature : candidates) {
            resolver.persistNew(creature);
            creatures.persist(creature);
        }
        creatures.flush();
        history.markSuccess(operationId, candidates.size(), actor);
        FaultInjection.check(FaultPoint.BEFORE_DB_COMMIT);
        return candidates.size();
    }

    private static List<String> limit(List<String> errors) {
        if (errors.size() <= CreatureJsonParser.MAX_ERRORS) {
            return errors;
        }
        List<String> limited = new ArrayList<>(errors.subList(0, CreatureJsonParser.MAX_ERRORS));
        limited.add("…и ещё ошибок: " + (errors.size() - CreatureJsonParser.MAX_ERRORS));
        return limited;
    }

    private static String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
    }

    private static BusinessException asBusinessFailure(RuntimeException e) {
        if (e instanceof BusinessException business) {
            return business;
        }
        if (TransactionFailures.isConnectionFailure(e)) {
            return new ServiceUnavailableException("База данных недоступна: объекты не добавлены, "
                    + "файл в MinIO не сохранён", e);
        }
        return null;
    }

    private static ImportErrorType errorType(BusinessException e) {
        if (e instanceof UniquenessException) {
            return ImportErrorType.UNIQUENESS;
        }
        if (e instanceof ConflictException || e instanceof DataIntegrityException) {
            return ImportErrorType.CONFLICT;
        }
        if (e instanceof ServiceBusyException) {
            return ImportErrorType.BUSY;
        }
        if (e instanceof ServiceUnavailableException) {
            return ImportErrorType.UNAVAILABLE;
        }
        return ImportErrorType.VALIDATION;
    }

    private static String cleanFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        String name = fileName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).strip();
        return name.length() > 255 ? name.substring(0, 255) : name;
    }
}
