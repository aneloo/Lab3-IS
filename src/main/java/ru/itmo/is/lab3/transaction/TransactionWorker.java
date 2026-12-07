package ru.itmo.is.lab3.transaction;

import jakarta.annotation.Resource;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import jakarta.transaction.TransactionSynchronizationRegistry;
import ru.itmo.is.lab3.datasource.JtaDataSource;
import ru.itmo.is.lab3.exception.BusinessException;
import ru.itmo.is.lab3.repository.TransactionSettingsRepository;

import java.util.function.Supplier;

@Stateless
public class TransactionWorker {

    @Inject
    private TransactionSettingsRepository settings;

    @Resource
    private TransactionSynchronizationRegistry registry;

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public <T> T execute(IsolationLevel level, Supplier<T> work) {
        registry.putResource(JtaDataSource.ISOLATION_KEY, level.jdbcLevel());
        try {
            T result = work.get();
            settings.flush();
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            if (TransactionFailures.isRetryable(e)) {
                throw new RetryableConflictException(e);
            }
            throw e;
        }
    }
}
