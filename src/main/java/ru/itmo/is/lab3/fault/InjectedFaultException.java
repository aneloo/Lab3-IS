package ru.itmo.is.lab3.fault;

public class InjectedFaultException extends RuntimeException {

    public InjectedFaultException(FaultPoint point) {
        super("Искусственная ошибка в бизнес-логике: " + point);
    }
}
