package ru.itmo.is.lab3.dto;

import java.io.Serializable;

public record CacheRegionStatsDto(String region,
                                  long entries,
                                  long hits,
                                  long misses,
                                  float hitPercentage,
                                  long puts,
                                  long removals,
                                  long evictions,
                                  long expirations) implements Serializable {
}
