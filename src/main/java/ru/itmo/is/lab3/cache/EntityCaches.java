package ru.itmo.is.lab3.cache;

import org.ehcache.Cache;
import org.ehcache.CacheManager;
import org.ehcache.core.EhcacheManager;
import org.ehcache.core.internal.statistics.DefaultStatisticsService;
import org.ehcache.core.spi.service.StatisticsService;
import org.ehcache.core.statistics.CacheStatistics;
import org.ehcache.xml.XmlConfiguration;
import org.eclipse.persistence.internal.identitymaps.CacheKey;

import java.net.URL;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;

public final class EntityCaches {

    private static final String CONFIG = "/ehcache.xml";
    private static final Logger LOG = Logger.getLogger(EntityCaches.class.getName());

    private static CacheManager manager;
    private static StatisticsService statistics;

    private EntityCaches() {
    }

    public static synchronized Cache<Object, CacheKey> cache(String name) {
        return manager().getCache(name, Object.class, CacheKey.class);
    }

    public static synchronized Set<String> names() {
        return manager == null ? Set.of() : new TreeSet<>(manager.getRuntimeConfiguration().getCacheConfigurations().keySet());
    }

    public static synchronized CacheStatistics statistics(String name) {
        return statistics == null ? null : statistics.getCacheStatistics(name);
    }

    public static synchronized void close() {
        if (manager != null) {
            manager.close();
            manager = null;
            statistics = null;
        }
    }

    private static CacheManager manager() {
        if (manager == null) {
            URL config = EntityCaches.class.getResource(CONFIG);
            if (config == null) {
                throw new IllegalStateException("Не найден файл конфигурации " + CONFIG);
            }
            statistics = new DefaultStatisticsService();
            EhcacheManager created = new EhcacheManager(
                    new XmlConfiguration(config, EntityCaches.class.getClassLoader()), List.of(statistics));
            created.init();
            manager = created;
            LOG.info("L2-кэш Ehcache запущен, регионы: " + names());
        }
        return manager;
    }
}
