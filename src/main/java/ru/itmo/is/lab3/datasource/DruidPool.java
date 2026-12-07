package ru.itmo.is.lab3.datasource;

import com.alibaba.druid.pool.DruidDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Logger;

public final class DruidPool {

    private static final String CONFIG = "/druid.properties";
    private static final String PREFIX = "druid.";
    private static final Logger LOG = Logger.getLogger(DruidPool.class.getName());

    private static DruidDataSource dataSource;

    private DruidPool() {
    }

    public static synchronized DruidDataSource get() {
        if (dataSource == null) {
            dataSource = create();
        }
        return dataSource;
    }

    public static synchronized DruidDataSource peek() {
        return dataSource;
    }

    public static synchronized void close() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }

    private static DruidDataSource create() {
        Properties config = new Properties();
        try (InputStream in = DruidPool.class.getResourceAsStream(CONFIG)) {
            if (in != null) {
                config.load(in);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        System.getProperties().stringPropertyNames().stream()
                .filter(name -> name.startsWith(PREFIX))
                .forEach(name -> config.setProperty(name, System.getProperty(name)));
        DruidDataSource pool = new DruidDataSource();
        pool.configFromPropeties(config);
        try {
            pool.init();
        } catch (SQLException e) {
            LOG.warning("Пул Druid создан, но первые соединения не открылись: " + e.getMessage());
        }
        LOG.info("Пул Druid " + pool.getName() + ": " + pool.getUrl() + ", initialSize=" + pool.getInitialSize()
                + ", minIdle=" + pool.getMinIdle() + ", maxActive=" + pool.getMaxActive());
        return pool;
    }
}
