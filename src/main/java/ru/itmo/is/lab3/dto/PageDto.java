package ru.itmo.is.lab3.dto;

import java.util.List;

public record PageDto<T>(List<T> items, long total) {
}
