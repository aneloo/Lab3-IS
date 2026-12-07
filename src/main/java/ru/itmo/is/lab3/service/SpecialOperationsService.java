package ru.itmo.is.lab3.service;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.cache.LogCacheStatistics;
import ru.itmo.is.lab3.dto.BookCreatureDto;
import ru.itmo.is.lab3.event.ChangeEvent;
import ru.itmo.is.lab3.exception.NotFoundException;
import ru.itmo.is.lab3.exception.TranslatePersistenceErrors;
import ru.itmo.is.lab3.exception.ValidationException;
import ru.itmo.is.lab3.mapper.BookCreatureMapper;
import ru.itmo.is.lab3.model.BookCreature;
import ru.itmo.is.lab3.model.Ring;
import ru.itmo.is.lab3.repository.BookCreatureRepository;
import ru.itmo.is.lab3.transaction.TransactionRunner;

import java.util.Optional;
import java.util.OptionalDouble;

@Stateless
@TranslatePersistenceErrors
@LogCacheStatistics
public class SpecialOperationsService {

    @Inject
    private BookCreatureRepository creatures;

    @Inject
    private BookCreatureMapper mapper;

    @Inject
    private TransactionRunner tx;

    @Inject
    private Event<ChangeEvent> changes;

    public OptionalDouble averageAttackLevel() {
        return creatures.findAllAttackLevels().stream().mapToInt(Integer::intValue).average();
    }

    public long countDefenseLessThan(Float value) {
        return creatures.countDefenseLessThan(requireValue(value));
    }

    public long countDefenseGreaterThan(Float value) {
        return creatures.countDefenseGreaterThan(requireValue(value));
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void swapRings(Long firstId, Long secondId, String actor) {
        if (firstId == null || secondId == null) {
            throw new ValidationException("Для обмена нужно указать двух персонажей");
        }
        if (firstId.equals(secondId)) {
            throw new ValidationException("Для обмена нужно указать двух разных персонажей");
        }
        tx.lockingWrite(() -> doSwapRings(firstId, secondId, actor));
    }

    private void doSwapRings(long firstId, long secondId, String actor) {
        long lowId = Math.min(firstId, secondId);
        long highId = Math.max(firstId, secondId);
        BookCreature low = creatures.findByIdForUpdate(lowId)
                .orElseThrow(() -> new NotFoundException("Персонаж #" + lowId + " не найден"));
        BookCreature high = creatures.findByIdForUpdate(highId)
                .orElseThrow(() -> new NotFoundException("Персонаж #" + highId + " не найден"));

        Ring lowRing = low.getRing();
        Ring highRing = high.getRing();
        if (lowRing == null && highRing == null) {
            throw new ValidationException("У обоих персонажей нет колец - обменивать нечего");
        }

        creatures.forceVersionIncrement(low);
        creatures.forceVersionIncrement(high);
        low.setRing(null);
        high.setRing(null);
        creatures.flush();
        low.setRing(highRing);
        high.setRing(lowRing);
        creatures.flush();

        changes.fire(ChangeEvent.ringsSwapped(firstId, secondId, actor));
    }

    public Optional<BookCreatureDto> findWithStrongestRing() {
        return creatures.findWithStrongestRing().map(mapper::toDto);
    }

    private static float requireValue(Float value) {
        if (value == null) {
            throw new ValidationException("Введите уровень защиты");
        }
        return value;
    }
}
