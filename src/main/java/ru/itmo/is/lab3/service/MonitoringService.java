package ru.itmo.is.lab3.service;

import com.alibaba.druid.pool.DruidDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.ehcache.core.statistics.CacheStatistics;
import org.ehcache.core.statistics.TierStatistics;
import ru.itmo.is.lab3.cache.CacheStatisticsLogging;
import ru.itmo.is.lab3.cache.EntityCaches;
import ru.itmo.is.lab3.datasource.DruidPool;
import ru.itmo.is.lab3.dto.CacheRegionStatsDto;
import ru.itmo.is.lab3.dto.PoolStatsDto;
import ru.itmo.is.lab3.dto.SystemStatusDto;
import ru.itmo.is.lab3.fault.FaultInjection;
import ru.itmo.is.lab3.fault.FaultPoint;
import ru.itmo.is.lab3.storage.ImportFileStorage;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class MonitoringService {

    @PersistenceUnit(unitName = "bookCreaturesPU")
    private EntityManagerFactory emf;

    @Inject
    private CacheStatisticsLogging cacheLogging;

    @Inject
    private ImportFileStorage storage;

    @Inject
    private ImportRecoveryService recovery;

    public SystemStatusDto status() {
        return new SystemStatusDto(poolStats(), cacheStats(), cacheLogging.isEnabled(), FaultInjection.current(),
                storage.describe());
    }

    public void setCacheStatisticsLogging(boolean enabled) {
        cacheLogging.setEnabled(enabled);
    }

    public void clearCacheStatistics() {
        for (String region : EntityCaches.names()) {
            CacheStatistics statistics = EntityCaches.statistics(region);
            if (statistics != null) {
                statistics.clear();
            }
        }
    }

    public void evictCache() {
        emf.getCache().evictAll();
    }

    public void setFault(FaultPoint point) {
        FaultInjection.set(point);
    }

    public int recoverImports() {
        return recovery.recoverOlderThan(5);
    }

    private static PoolStatsDto poolStats() {
        DruidDataSource pool = DruidPool.peek();
        if (pool == null) {
            return null;
        }
        return new PoolStatsDto(pool.getName(), pool.getUrl(), pool.getActiveCount(), pool.getPoolingCount(),
                pool.getMaxActive(), pool.getActivePeak(), pool.getWaitThreadCount(), pool.getCreateCount(),
                pool.getDestroyCount(), pool.getConnectCount(), pool.getCloseCount(), pool.getConnectErrorCount());
    }

    private static List<CacheRegionStatsDto> cacheStats() {
        List<CacheRegionStatsDto> regions = new ArrayList<>();
        for (String region : EntityCaches.names()) {
            CacheStatistics s = EntityCaches.statistics(region);
            if (s == null) {
                continue;
            }
            TierStatistics heap = s.getTierStatistics().get("OnHeap");
            regions.add(new CacheRegionStatsDto(region, heap == null ? 0 : heap.getMappings(), s.getCacheHits(),
                    s.getCacheMisses(), s.getCacheHitPercentage(), s.getCachePuts(), s.getCacheRemovals(),
                    s.getCacheEvictions(), s.getCacheExpirations()));
        }
        return regions;
    }
}
