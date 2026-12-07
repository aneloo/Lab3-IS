package ru.itmo.is.lab3.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.dto.CreatureRequest;
import ru.itmo.is.lab3.mapper.BookCreatureMapper;
import ru.itmo.is.lab3.model.BookCreature;

import java.time.LocalDateTime;

@ApplicationScoped
public class CreatureFactory {

    @Inject
    private BookCreatureMapper mapper;

    @Inject
    private RelatedObjectResolver resolver;

    public BookCreature create(CreatureRequest request, LocalDateTime creationDate) {
        BookCreature creature = new BookCreature();
        mapper.updateFields(request.creature(), creature);
        creature.setCreationDate(creationDate);
        creature.setRing(resolver.resolveRing(request.ring(), null, null));
        creature.setCoordinates(resolver.resolveCoordinates(request.coordinates(), null));
        creature.setCreatureLocation(resolver.resolveCity(request.city(), null));
        return creature;
    }
}
