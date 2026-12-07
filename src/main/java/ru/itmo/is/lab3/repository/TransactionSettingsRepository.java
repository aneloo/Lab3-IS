package ru.itmo.is.lab3.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@ApplicationScoped
public class TransactionSettingsRepository {

    @PersistenceContext(unitName = "bookCreaturesPU")
    private EntityManager em;

    public void flush() {
        em.flush();
    }
}
