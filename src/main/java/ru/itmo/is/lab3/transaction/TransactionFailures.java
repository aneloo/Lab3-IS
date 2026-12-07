package ru.itmo.is.lab3.transaction;

import java.net.ConnectException;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Set;

public final class TransactionFailures {

    public static final String SERIALIZATION_FAILURE = "40001";
    public static final String DEADLOCK_DETECTED = "40P01";
    public static final String CONNECTION_EXCEPTION_CLASS = "08";

    private TransactionFailures() {
    }

    public static boolean isRetryable(Throwable error) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Throwable> queue = new ArrayDeque<>();
        if (error != null) {
            queue.add(error);
        }
        while (!queue.isEmpty()) {
            Throwable t = queue.poll();
            if (!seen.add(t)) {
                continue;
            }
            if (t instanceof RetryableConflictException) {
                return true;
            }
            if (t instanceof SQLException sql && isRetryable(sql)) {
                return true;
            }
            String message = t.getMessage();
            if (message != null && (message.contains("could not serialize access")
                    || message.contains("deadlock detected"))) {
                return true;
            }
            if (t.getCause() != null) {
                queue.add(t.getCause());
            }
            Collections.addAll(queue, t.getSuppressed());
        }
        return false;
    }

    public static boolean isConnectionFailure(Throwable error) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable t = error; t != null && seen.add(t); t = t.getCause()) {
            if (t instanceof SQLException sql && sql.getSQLState() != null
                    && sql.getSQLState().startsWith(CONNECTION_EXCEPTION_CLASS)) {
                return true;
            }
            String type = t.getClass().getSimpleName();
            if (type.equals("GetConnectionTimeoutException") || type.equals("DataSourceNotAvailableException")
                    || type.equals("DataSourceClosedException") || t instanceof ConnectException) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRetryable(SQLException e) {
        for (SQLException s = e; s != null; s = s.getNextException()) {
            String state = s.getSQLState();
            if (SERIALIZATION_FAILURE.equals(state) || DEADLOCK_DETECTED.equals(state)) {
                return true;
            }
        }
        return false;
    }
}
