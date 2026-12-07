package ru.itmo.is.lab3.dto;

import java.io.Serializable;

public record UsageDto<T extends Serializable>(T item, long creatures) implements Serializable {
}
