package ru.itmo.is.lab3.service;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.config.AppSettings;
import ru.itmo.is.lab3.domain.FileState;
import ru.itmo.is.lab3.dto.ImportOperationDto;
import ru.itmo.is.lab3.storage.ImportFileStorage;

import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

@Singleton
@Startup
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class ImportRecoveryService {

    private static final Logger LOG = Logger.getLogger(ImportRecoveryService.class.getName());

    @Inject
    private ImportHistoryService history;

    @Inject
    private ImportFileStorage storage;

    @Inject
    private AppSettings settings;

    @Schedule(second = "*/30", minute = "*", hour = "*", persistent = false)
    public void recoverPending() {
        recoverOlderThan(settings.recoveryGraceSeconds());
    }

    public int recoverOlderThan(int seconds) {
        List<Long> pending;
        try {
            pending = history.findPendingFileIds(LocalDateTime.now().minusSeconds(seconds));
        } catch (RuntimeException e) {
            LOG.fine("Восстановление импорта отложено: " + e.getMessage());
            return 0;
        }
        int recovered = 0;
        for (long id : pending) {
            if (recover(id)) {
                recovered++;
            }
        }
        return recovered;
    }

    public boolean recover(long operationId) {
        try {
            ImportOperationDto operation = history.find(operationId).orElse(null);
            if (operation == null || operation.fileState() != FileState.PENDING) {
                return false;
            }
            switch (operation.status()) {
                case SUCCESS -> {
                    storage.commit(operationId);
                    history.markFileStored(operationId);
                    LOG.info("Восстановление: файл импорта #" + operationId + " зафиксирован в MinIO");
                }
                case FAILED -> {
                    storage.rollback(operationId);
                    history.markFileDiscarded(operationId);
                    LOG.info("Восстановление: подготовленный файл импорта #" + operationId + " удалён из MinIO");
                }
                case IN_PROGRESS -> {
                    if (history.abandon(operationId, "Операция прервана сбоем (БД или сервер были недоступны), "
                            + "изменения откачены при восстановлении")) {
                        storage.rollback(operationId);
                        history.markFileDiscarded(operationId);
                        LOG.info("Восстановление: зависший импорт #" + operationId + " отменён");
                    }
                }
            }
            return true;
        } catch (RuntimeException e) {
            LOG.warning("Восстановление импорта #" + operationId + " отложено: " + e.getMessage());
            return false;
        }
    }
}
