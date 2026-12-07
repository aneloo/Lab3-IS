package ru.itmo.is.lab3.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import ru.itmo.is.lab3.domain.UserRole;
import ru.itmo.is.lab3.model.AppUser;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UserRepository {

    @PersistenceContext(unitName = "bookCreaturesPU")
    private EntityManager em;

    public Optional<AppUser> findByUsername(String username) {
        return em.createQuery("SELECT u FROM AppUser u WHERE u.username = :u", AppUser.class)
                .setParameter("u", username).getResultList().stream().findFirst();
    }

    public Optional<AppUser> findByIdForUpdate(long id) {
        return Optional.ofNullable(em.find(AppUser.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    public List<AppUser> findAll() {
        return em.createQuery("SELECT u FROM AppUser u ORDER BY u.id", AppUser.class).getResultList();
    }

    public long countByRole(UserRole role) {
        return em.createQuery("SELECT COUNT(u) FROM AppUser u WHERE u.role = :r", Long.class)
                .setParameter("r", role).getSingleResult();
    }

    public void persist(AppUser user) {
        em.persist(user);
        em.flush();
    }

    public void flush() {
        em.flush();
    }
}
