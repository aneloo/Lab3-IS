package ru.itmo.is.lab3.cache;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.logging.Logger;

@ApplicationScoped
public class CacheStatisticsLogging {

    public static final String PROPERTY = "bookcreatures.cache.log-statistics";

    private static final Logger LOG = Logger.getLogger(CacheStatisticsLogging.class.getName());

    private volatile boolean enabled = Boolean.getBoolean(PROPERTY);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        LOG.info("Логирование статистики L2-кэша " + (enabled ? "включено" : "выключено"));
    }
}
