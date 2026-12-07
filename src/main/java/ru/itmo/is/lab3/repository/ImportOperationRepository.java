package ru.itmo.is.lab3.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import ru.itmo.is.lab3.domain.FileState;
import ru.itmo.is.lab3.model.ImportOperation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ImportOperationRepository {

    @PersistenceContext(unitName = "bookCreaturesPU")
    private EntityManager em;

    public void persist(ImportOperation operation) {
        em.persist(operation);
        em.flush();
    }

    public Optional<ImportOperation> findById(long id) {
        return Optional.ofNullable(em.find(ImportOperation.class, id));
    }

    public Optional<ImportOperation> findByIdForUpdate(long id) {
        return Optional.ofNullable(em.find(ImportOperation.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    public List<Long> findPendingFileIds(LocalDateTime startedBefore) {
        return em.createQuery("SELECT o.id FROM ImportOperation o WHERE o.fileState = :pending"
                        + " AND o.startedAt < :before ORDER BY o.id", Long.class)
                .setParameter("pending", FileState.PENDING)
                .setParameter("before", startedBefore)
                .getResultList();
    }

    public List<ImportOperation> findPage(Long userId, int first, int pageSize) {
        TypedQuery<ImportOperation> query = em.createQuery("SELECT o FROM ImportOperation o JOIN FETCH o.user u"
                + (userId == null ? "" : " WHERE u.id = :uid") + " ORDER BY o.id DESC", ImportOperation.class);
        if (userId != null) {
            query.setParameter("uid", userId);
        }
        return query.setFirstResult(first).setMaxResults(pageSize).getResultList();
    }

    public long count(Long userId) {
        TypedQuery<Long> query = em.createQuery("SELECT COUNT(o) FROM ImportOperation o"
                + (userId == null ? "" : " WHERE o.user.id = :uid"), Long.class);
        if (userId != null) {
            query.setParameter("uid", userId);
        }
        return query.getSingleResult();
    }
}
