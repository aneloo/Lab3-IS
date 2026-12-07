package ru.itmo.is.lab3.transaction;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.config.AppSettings;
import ru.itmo.is.lab3.exception.BusinessException;
import ru.itmo.is.lab3.exception.ServiceBusyException;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

@Stateless
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class TransactionRunner {

    private static final Logger LOG = Logger.getLogger(TransactionRunner.class.getName());

    @Inject
    private TransactionWorker worker;

    @Inject
    private AppSettings settings;

    public <T> T uniqueCheckedWrite(Supplier<T> work) {
        return run(settings.uniqueCheckIsolation(), work);
    }

    public <T> T lockingWrite(Supplier<T> work) {
        return run(IsolationLevel.READ_COMMITTED, work);
    }

    public void lockingWrite(Runnable work) {
        run(IsolationLevel.READ_COMMITTED, () -> {
            work.run();
            return null;
        });
    }

    public <T> T run(IsolationLevel level, Supplier<T> work) {
        int maxAttempts = settings.maxAttempts();
        for (int attempt = 1; ; attempt++) {
            try {
                return worker.execute(level, work);
            } catch (BusinessException e) {
                throw e;
            } catch (RuntimeException e) {
                if (!TransactionFailures.isRetryable(e)) {
                    throw e;
                }
                if (attempt >= maxAttempts) {
                    LOG.log(Level.WARNING, "Транзакция ({0}) не прошла за {1} попыток из-за конкурентных изменений",
                            new Object[]{level, maxAttempts});
                    throw new ServiceBusyException("Не удалось выполнить операцию: данные одновременно меняют "
                            + "другие пользователи. Повторите попытку.");
                }
                backoff(attempt);
            }
        }
    }

    private static void backoff(int attempt) {
        long base = Math.min(200L, 10L << Math.min(attempt, 5));
        long delay = base / 2 + ThreadLocalRandom.current().nextLong(base);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceBusyException("Операция прервана");
        }
    }
}
