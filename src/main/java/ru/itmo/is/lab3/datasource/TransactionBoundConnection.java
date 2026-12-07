package ru.itmo.is.lab3.datasource;

import jakarta.transaction.RollbackException;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.SystemException;
import jakarta.transaction.Transaction;
import jakarta.transaction.TransactionSynchronizationRegistry;

import javax.transaction.xa.XAException;
import javax.transaction.xa.XAResource;
import javax.transaction.xa.Xid;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

final class TransactionBoundConnection implements XAResource, Synchronization {

    private static final Logger LOG = Logger.getLogger(TransactionBoundConnection.class.getName());

    private final Connection physical;
    private final Connection handle;
    private Integer restoreIsolation;

    private TransactionBoundConnection(Connection physical) {
        this.physical = physical;
        this.handle = (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                    String name = method.getName();
                    if (name.equals("close") || name.equals("setAutoCommit") || name.equals("setTransactionIsolation")) {
                        return null;
                    }
                    if ((name.equals("commit") || name.equals("rollback")) && (args == null || args.length == 0)) {
                        throw new SQLException("Соединение управляется JTA-транзакцией");
                    }
                    try {
                        return method.invoke(physical, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    static TransactionBoundConnection enlist(Connection physical, Integer isolation, Transaction transaction,
                                             TransactionSynchronizationRegistry registry) throws SQLException {
        TransactionBoundConnection bound = new TransactionBoundConnection(physical);
        try {
            if (isolation != null && isolation != physical.getTransactionIsolation()) {
                bound.restoreIsolation = physical.getTransactionIsolation();
                physical.setTransactionIsolation(isolation);
            }
            physical.setAutoCommit(false);
            if (!transaction.enlistResource(bound)) {
                throw new SQLException("JTA-транзакция не приняла соединение");
            }
            registry.registerInterposedSynchronization(bound);
            return bound;
        } catch (RollbackException | SystemException | RuntimeException e) {
            bound.release();
            throw new SQLException("Не удалось подключить соединение к JTA-транзакции", e);
        } catch (SQLException e) {
            bound.release();
            throw e;
        }
    }

    Connection handle() {
        return handle;
    }

    @Override
    public void commit(Xid xid, boolean onePhase) throws XAException {
        try {
            physical.commit();
        } catch (SQLException e) {
            throw failure(XAException.XA_RBROLLBACK, e);
        }
    }

    @Override
    public void rollback(Xid xid) throws XAException {
        try {
            physical.rollback();
        } catch (SQLException e) {
            throw failure(XAException.XAER_RMERR, e);
        }
    }

    @Override
    public int prepare(Xid xid) throws XAException {
        throw new XAException(XAException.XAER_PROTO);
    }

    @Override
    public void start(Xid xid, int flags) {
    }

    @Override
    public void end(Xid xid, int flags) {
    }

    @Override
    public void forget(Xid xid) {
    }

    @Override
    public Xid[] recover(int flag) {
        return new Xid[0];
    }

    @Override
    public boolean isSameRM(XAResource other) {
        return other == this;
    }

    @Override
    public int getTransactionTimeout() {
        return 0;
    }

    @Override
    public boolean setTransactionTimeout(int seconds) {
        return false;
    }

    @Override
    public void beforeCompletion() {
    }

    @Override
    public void afterCompletion(int status) {
        if (status != Status.STATUS_COMMITTED) {
            try {
                physical.rollback();
            } catch (SQLException e) {
                LOG.log(Level.FINE, "Откат соединения после завершения транзакции не удался", e);
            }
        }
        release();
    }

    private void release() {
        try {
            physical.setAutoCommit(true);
            if (restoreIsolation != null) {
                physical.setTransactionIsolation(restoreIsolation);
            }
        } catch (SQLException e) {
            LOG.log(Level.FINE, "Не удалось вернуть autocommit", e);
        }
        try {
            physical.close();
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "Не удалось вернуть соединение в пул Druid", e);
        }
    }

    private static XAException failure(int code, SQLException cause) {
        XAException e = new XAException(code);
        e.initCause(cause);
        return e;
    }
}
