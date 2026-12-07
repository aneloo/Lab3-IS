package ru.itmo.is.lab3.dto;

import java.io.Serializable;

public record PoolStatsDto(String name,
                           String url,
                           int active,
                           int idle,
                           int maxActive,
                           int activePeak,
                           int waitingThreads,
                           long created,
                           long destroyed,
                           long borrowed,
                           long returned,
                           long connectErrors) implements Serializable {
}
