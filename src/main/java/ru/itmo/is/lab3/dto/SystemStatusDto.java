package ru.itmo.is.lab3.dto;

import ru.itmo.is.lab3.fault.FaultPoint;

import java.io.Serializable;
import java.util.List;

public record SystemStatusDto(PoolStatsDto pool,
                              List<CacheRegionStatsDto> cache,
                              boolean cacheStatisticsLogging,
                              FaultPoint fault,
                              String storage) implements Serializable {
}
