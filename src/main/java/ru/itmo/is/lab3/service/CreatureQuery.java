package ru.itmo.is.lab3.service;

import java.util.Map;

public record CreatureQuery(int first, int pageSize, String sortField, boolean ascending,
                            Map<String, String> filters) {
}
