package ru.itmo.is.lab3.datasource;

import jakarta.transaction.Status;
import jakarta.transaction.SystemException;
import jakarta.transaction.Transaction;
import jakarta.transaction.TransactionManager;
import jakarta.transaction.TransactionSynchronizationRegistry;
import ru.itmo.is.lab3.fault.FaultInjection;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;

public class JtaDataSource implements DataSource {

    public static final String ISOLATION_KEY = JtaDataSource.class.getName() + ".isolation";

    private static final String TRANSACTION_MANAGER = "java:jboss/TransactionManager";
    private static final String SYNCHRONIZATION_REGISTRY = "java:jboss/TransactionSynchronizationRegistry";

    private final DataSource pool;
    private volatile TransactionManager transactionManager;
    private volatile TransactionSynchronizationRegistry registry;

    public JtaDataSource(DataSource pool) {
        this.pool = pool;
    }

    @Override
    public Connection getConnection() throws SQLException {
        if (FaultInjection.isDatabaseDown()) {
            throw new SQLException("Соединение с базой данных отклонено (имитация отказа БД)", "08001");
        }
        Transaction transaction = activeTransaction();
        if (transaction == null) {
            return pool.getConnection();
        }
        TransactionBoundConnection bound = (TransactionBoundConnection) registry().getResource(this);
        if (bound == null) {
            bound = TransactionBoundConnection.enlist(pool.getConnection(),
                    (Integer) registry().getResource(ISOLATION_KEY), transaction, registry());
            registry().putResource(this, bound);
        }
        return bound.handle();
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return getConnection();
    }

    private Transaction activeTransaction() throws SQLException {
        try {
            Transaction transaction = transactionManager().getTransaction();
            return transaction != null && transaction.getStatus() == Status.STATUS_ACTIVE ? transaction : null;
        } catch (SystemException e) {
            throw new SQLException("Не удалось получить текущую JTA-транзакцию", e);
        }
    }

    private TransactionManager transactionManager() throws SQLException {
        if (transactionManager == null) {
            transactionManager = lookup(TRANSACTION_MANAGER, TransactionManager.class);
        }
        return transactionManager;
    }

    private TransactionSynchronizationRegistry registry() throws SQLException {
        if (registry == null) {
            registry = lookup(SYNCHRONIZATION_REGISTRY, TransactionSynchronizationRegistry.class);
        }
        return registry;
    }

    private static <T> T lookup(String name, Class<T> type) throws SQLException {
        try {
            return type.cast(new InitialContext().lookup(name));
        } catch (NamingException e) {
            throw new SQLException("JNDI-ресурс " + name + " недоступен", e);
        }
    }

    @Override
    public PrintWriter getLogWriter() throws SQLException {
        return pool.getLogWriter();
    }

    @Override
    public void setLogWriter(PrintWriter out) throws SQLException {
        pool.setLogWriter(out);
    }

    @Override
    public void setLoginTimeout(int seconds) throws SQLException {
        pool.setLoginTimeout(seconds);
    }

    @Override
    public int getLoginTimeout() throws SQLException {
        return pool.getLoginTimeout();
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        return Logger.getLogger(JtaDataSource.class.getPackageName());
    }

    @Override
    public <T> T unwrap(Class<T> type) throws SQLException {
        return type.isInstance(this) ? type.cast(this) : pool.unwrap(type);
    }

    @Override
    public boolean isWrapperFor(Class<?> type) throws SQLException {
        return type.isInstance(this) || pool.isWrapperFor(type);
    }
}
