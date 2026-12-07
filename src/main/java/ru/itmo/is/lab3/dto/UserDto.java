package ru.itmo.is.lab3.dto;

import ru.itmo.is.lab3.domain.UserRole;

import java.io.Serializable;
import java.time.LocalDateTime;

public record UserDto(Long id, String username, UserRole role, LocalDateTime createdAt) implements Serializable {
}
