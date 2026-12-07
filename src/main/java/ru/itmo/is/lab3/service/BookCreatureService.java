package ru.itmo.is.lab3.service;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.cache.LogCacheStatistics;
import ru.itmo.is.lab3.dto.BookCreatureDto;
import ru.itmo.is.lab3.dto.CreatureRequest;
import ru.itmo.is.lab3.dto.RelationLink;
import ru.itmo.is.lab3.dto.RingDto;
import ru.itmo.is.lab3.event.ChangeEvent;
import ru.itmo.is.lab3.exception.ConflictException;
import ru.itmo.is.lab3.exception.NotFoundException;
import ru.itmo.is.lab3.exception.TranslatePersistenceErrors;
import ru.itmo.is.lab3.exception.ValidationException;
import ru.itmo.is.lab3.mapper.BookCreatureMapper;
import ru.itmo.is.lab3.model.BookCreature;
import ru.itmo.is.lab3.model.Coordinates;
import ru.itmo.is.lab3.model.MagicCity;
import ru.itmo.is.lab3.model.Ring;
import ru.itmo.is.lab3.repository.BookCreatureRepository;
import ru.itmo.is.lab3.transaction.TransactionRunner;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Stateless
@TranslatePersistenceErrors
@LogCacheStatistics
public class BookCreatureService {

    @Inject
    private BookCreatureRepository creatures;

    @Inject
    private CreatureQueryTranslator queryTranslator;

    @Inject
    private CreatureFactory factory;

    @Inject
    private RelatedObjectResolver resolver;

    @Inject
    private CreatureValidator validator;

    @Inject
    private UniquenessService uniqueness;

    @Inject
    private BookCreatureMapper mapper;

    @Inject
    private TransactionRunner tx;

    @Inject
    private Event<ChangeEvent> changes;

    public List<BookCreatureDto> findPage(CreatureQuery query) {
        return queryTranslator.translate(query)
                .map(criteria -> mapper.toDtoList(creatures.findPage(criteria)))
                .orElse(List.of());
    }

    public long count(CreatureQuery query) {
        return queryTranslator.translate(query).map(creatures::count).orElse(0L);
    }

    public Optional<BookCreatureDto> findById(long id) {
        return creatures.findById(id).map(mapper::toDto);
    }

    public BookCreatureDto getById(long id) {
        return findById(id).orElseThrow(() -> notFound(id));
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public BookCreatureDto create(CreatureRequest request, String actor) {
        validator.requireComplete(request);
        return tx.uniqueCheckedWrite(() -> doCreate(request, actor));
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public BookCreatureDto update(long id, CreatureRequest request, String actor) {
        validator.requireComplete(request);
        return tx.uniqueCheckedWrite(() -> doUpdate(id, request, actor));
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public BookCreatureDto replace(long id, Long expectedVersion, BookCreatureDto data, String actor) {
        if (expectedVersion == null) {
            throw new ValidationException("Укажите текущую версию объекта: ?version=N (поле version из GET)");
        }
        if (data == null) {
            throw new ValidationException("Не переданы данные объекта");
        }
        return tx.uniqueCheckedWrite(() -> doUpdate(id, replacement(id, expectedVersion, data), actor));
    }

    private BookCreatureDto doCreate(CreatureRequest request, String actor) {
        BookCreature creature = factory.create(request, LocalDateTime.now());
        validator.validate(creature);
        uniqueness.check(creature, request.coordinates().writesData(), request.city().writesData());
        uniqueness.pauseForRaceDemo();

        resolver.persistNew(creature);
        creatures.persist(creature);
        creatures.flush();

        changes.fire(ChangeEvent.creature(ChangeEvent.Type.CREATURE_CREATED, creature.getId(),
                creature.getName(), actor));
        return mapper.toDto(creature);
    }

    private BookCreatureDto doUpdate(long id, CreatureRequest request, String actor) {
        BookCreature creature = creatures.findByIdForUpdate(id).orElseThrow(() -> notFound(id));
        Long expectedVersion = request.creature().getVersion();
        if (expectedVersion == null || expectedVersion != creature.getVersion()) {
            throw new ConflictException("Объект #" + id + " уже изменил другой пользователь. "
                    + "Закройте окно и откройте редактирование заново, чтобы увидеть актуальные данные.");
        }

        Ring ring = resolver.resolveRing(request.ring(), creature.getRing(), creature.getId());
        Coordinates coordinates = resolver.resolveCoordinates(request.coordinates(), creature.getCoordinates());
        MagicCity city = resolver.resolveCity(request.city(), creature.getCreatureLocation());
        mapper.updateFields(request.creature(), creature);
        creature.setRing(ring);
        creature.setCoordinates(coordinates);
        creature.setCreatureLocation(city);

        validator.validate(creature);
        uniqueness.check(creature, request.coordinates().writesData(), request.city().writesData());
        uniqueness.pauseForRaceDemo();

        resolver.persistNew(creature);
        creatures.forceVersionIncrement(creature);
        creatures.flush();

        changes.fire(ChangeEvent.creature(ChangeEvent.Type.CREATURE_UPDATED, creature.getId(),
                creature.getName(), actor));
        return mapper.toDto(creature);
    }

    private CreatureRequest replacement(long id, long expectedVersion, BookCreatureDto data) {
        BookCreatureDto current = creatures.findById(id).map(mapper::toDto).orElseThrow(() -> notFound(id));
        data.setVersion(expectedVersion);

        if (data.getCoordinates() != null) {
            data.getCoordinates().setVersion(current.getCoordinates().getVersion());
        }
        if (data.getCreatureLocation() != null) {
            data.getCreatureLocation().setVersion(current.getCreatureLocation().getVersion());
        }
        RingDto ring = data.getRing();
        RelationLink<RingDto> ringLink;
        if (ring == null) {
            ringLink = RelationLink.none();
        } else if (current.getRing() != null) {
            ring.setVersion(current.getRing().getVersion());
            ringLink = RelationLink.current(ring);
        } else {
            ringLink = RelationLink.created(ring);
        }
        return new CreatureRequest(data, RelationLink.current(data.getCoordinates()),
                RelationLink.current(data.getCreatureLocation()), ringLink);
    }

    private static NotFoundException notFound(long id) {
        return new NotFoundException("Объект #" + id + " не найден: возможно, его уже удалили");
    }
}
