package ru.itmo.is.lab3.dto;

import java.util.List;

public record ErrorDto(String error, List<String> messages) {
}
