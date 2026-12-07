package ru.itmo.is.lab3.dto;

public record CreatureRequest(BookCreatureDto creature,
                              RelationLink<CoordinatesDto> coordinates,
                              RelationLink<MagicCityDto> city,
                              RelationLink<RingDto> ring) {

    public static CreatureRequest withNewObjects(BookCreatureDto creature) {
        return new CreatureRequest(creature,
                RelationLink.created(creature.getCoordinates()),
                RelationLink.created(creature.getCreatureLocation()),
                creature.getRing() == null ? RelationLink.none() : RelationLink.created(creature.getRing()));
    }
}
