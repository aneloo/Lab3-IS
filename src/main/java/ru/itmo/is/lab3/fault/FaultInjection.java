package ru.itmo.is.lab3.fault;

import java.util.Locale;
import java.util.logging.Logger;

public final class FaultInjection {

    public static final String PROPERTY = "bookcreatures.debug.fault";

    private static final Logger LOG = Logger.getLogger(FaultInjection.class.getName());

    private static volatile FaultPoint current = parse(System.getProperty(PROPERTY));

    private FaultInjection() {
    }

    public static FaultPoint current() {
        return current;
    }

    public static void set(FaultPoint point) {
        current = point == null ? FaultPoint.NONE : point;
        LOG.warning("Режим имитации сбоя: " + current);
    }

    public static boolean isDatabaseDown() {
        return current == FaultPoint.DATABASE_DOWN;
    }

    public static void check(FaultPoint point) {
        if (current != point) {
            return;
        }
        if (point == FaultPoint.DATABASE_DOWN_AFTER_STORAGE_PREPARE) {
            set(FaultPoint.DATABASE_DOWN);
            return;
        }
        LOG.warning("Срабатывает имитация сбоя " + point);
        throw new InjectedFaultException(point);
    }

    private static FaultPoint parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return FaultPoint.NONE;
        }
        try {
            return FaultPoint.valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return FaultPoint.NONE;
        }
    }
}
