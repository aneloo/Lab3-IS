package ru.itmo.is.lab3.cache;

import org.ehcache.core.statistics.CacheStatistics;

import java.util.LinkedHashMap;
import java.util.Map;

public record CacheSnapshot(Map<String, long[]> regions) {

    public static CacheSnapshot take() {
        Map<String, long[]> regions = new LinkedHashMap<>();
        for (String name : EntityCaches.names()) {
            CacheStatistics stats = EntityCaches.statistics(name);
            if (stats != null) {
                regions.put(name, new long[]{stats.getCacheHits(), stats.getCacheMisses()});
            }
        }
        return new CacheSnapshot(regions);
    }

    public long hits() {
        return regions.values().stream().mapToLong(v -> v[0]).sum();
    }

    public long misses() {
        return regions.values().stream().mapToLong(v -> v[1]).sum();
    }

    public String describeSince(CacheSnapshot before) {
        StringBuilder details = new StringBuilder();
        regions.forEach((name, now) -> {
            long[] was = before.regions.getOrDefault(name, new long[2]);
            long hits = now[0] - was[0];
            long misses = now[1] - was[1];
            if (hits != 0 || misses != 0) {
                details.append(details.isEmpty() ? "" : ", ").append(name).append(' ').append(hits).append('/').append(misses);
            }
        });
        return "hits +" + (hits() - before.hits()) + ", misses +" + (misses() - before.misses())
                + (details.isEmpty() ? "" : " [" + details + "]")
                + "; всего hits " + hits() + ", misses " + misses();
    }
}
