package ru.itmo.is.lab3.dto;

public record RelationLink<T>(LinkMode mode, Long existingId, T data) {

    public static <T> RelationLink<T> created(T data) {
        return new RelationLink<>(LinkMode.NEW, null, data);
    }

    public static <T> RelationLink<T> current(T data) {
        return new RelationLink<>(LinkMode.CURRENT, null, data);
    }

    public static <T> RelationLink<T> none() {
        return new RelationLink<>(LinkMode.NONE, null, null);
    }

    public boolean is(LinkMode expected) {
        return mode == expected;
    }

    public boolean writesData() {
        return mode == LinkMode.NEW || (mode == LinkMode.CURRENT && data != null);
    }
}
