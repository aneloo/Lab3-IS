package ru.itmo.is.lab3.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.config.AppSettings;
import ru.itmo.is.lab3.domain.BookCreatureType;
import ru.itmo.is.lab3.exception.UniquenessException;
import ru.itmo.is.lab3.model.BookCreature;
import ru.itmo.is.lab3.model.Coordinates;
import ru.itmo.is.lab3.model.MagicCity;
import ru.itmo.is.lab3.repository.BookCreatureRepository;
import ru.itmo.is.lab3.repository.CreatureRef;
import ru.itmo.is.lab3.repository.RelatedObjectsRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@ApplicationScoped
public class UniquenessService {

    private static final int CHUNK = 500;

    @Inject
    private BookCreatureRepository creatures;

    @Inject
    private RelatedObjectsRepository related;

    @Inject
    private AppSettings settings;

    public void check(BookCreature creature, boolean newCoordinates, boolean newCity) {
        List<String> errors = new ArrayList<>();
        Long creatureId = creature.getId() == 0 ? null : creature.getId();
        String key = nameKey(creature.getName());
        if (key != null) {
            creatures.findByNameKeys(List.of(key)).stream()
                    .filter(found -> !Objects.equals(found.id(), creatureId))
                    .findFirst()
                    .ifPresent(found -> errors.add(nameTaken(found)));
        }
        Coordinates coordinates = creature.getCoordinates();
        if (newCoordinates && coordinates != null && coordinates.getX() != null && coordinates.getY() != null) {
            String coordinatesKey = coordinatesKey(coordinates);
            related.findCoordinatesByXIn(List.of(coordinates.getX())).stream()
                    .filter(found -> !Objects.equals(found.getId(), coordinates.getId()))
                    .filter(found -> coordinatesKey(found).equals(coordinatesKey))
                    .findFirst()
                    .ifPresent(found -> errors.add(coordinatesTaken(found)));
        }
        MagicCity city = creature.getCreatureLocation();
        if (newCity && city != null && Boolean.TRUE.equals(city.getCapital()) && city.getGovernor() != null) {
            related.findCapitals(List.of(city.getGovernor())).stream()
                    .filter(found -> !Objects.equals(found.getId(), city.getId()))
                    .findFirst()
                    .ifPresent(found -> errors.add(capitalTaken(found)));
        }
        if (!errors.isEmpty()) {
            throw new UniquenessException(errors);
        }
    }

    public List<String> findViolations(List<BookCreature> candidates) {
        Map<String, CreatureRef> existingNames = existingNames(candidates);
        Map<String, Coordinates> existingCoordinates = existingCoordinates(candidates);
        Map<BookCreatureType, MagicCity> existingCapitals = existingCapitals(candidates);

        Map<String, Integer> namesInFile = new HashMap<>();
        Map<String, Integer> coordinatesInFile = new HashMap<>();
        Map<BookCreatureType, Integer> capitalsInFile = new EnumMap<>(BookCreatureType.class);
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < candidates.size(); i++) {
            BookCreature creature = candidates.get(i);
            String prefix = recordPrefix(i);

            String key = nameKey(creature.getName());
            Integer sameName = namesInFile.putIfAbsent(key, i);
            if (sameName != null) {
                errors.add(prefix + "имя «" + creature.getName() + "» уже есть в записи №" + (sameName + 1)
                        + "; имена персонажей должны быть уникальны");
            } else if (existingNames.containsKey(key)) {
                errors.add(prefix + nameTaken(existingNames.get(key)));
            }

            Coordinates coordinates = creature.getCoordinates();
            String coordinatesKey = coordinatesKey(coordinates);
            Integer sameCoordinates = coordinatesInFile.putIfAbsent(coordinatesKey, i);
            if (sameCoordinates != null) {
                errors.add(prefix + "координаты (" + coordinates.getX() + "; " + coordinates.getY()
                        + ") уже есть в записи №" + (sameCoordinates + 1) + "; пара (x, y) должна быть уникальной");
            } else if (existingCoordinates.containsKey(coordinatesKey)) {
                errors.add(prefix + coordinatesTaken(existingCoordinates.get(coordinatesKey)));
            }

            MagicCity city = creature.getCreatureLocation();
            if (Boolean.TRUE.equals(city.getCapital())) {
                Integer sameCapital = capitalsInFile.putIfAbsent(city.getGovernor(), i);
                if (sameCapital != null) {
                    errors.add(prefix + "столица с правителем " + city.getGovernor() + " уже задана в записи №"
                            + (sameCapital + 1) + "; у каждого правителя может быть только одна столица");
                } else if (existingCapitals.containsKey(city.getGovernor())) {
                    errors.add(prefix + capitalTaken(existingCapitals.get(city.getGovernor())));
                }
            }
        }
        return errors;
    }

    public void pauseForRaceDemo() {
        int delay = settings.raceDelayMillis();
        if (delay <= 0) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static String recordPrefix(int index) {
        return "Запись №" + (index + 1) + ": ";
    }

    private Map<String, CreatureRef> existingNames(List<BookCreature> candidates) {
        Set<String> keys = new LinkedHashSet<>();
        candidates.forEach(c -> keys.add(nameKey(c.getName())));
        Map<String, CreatureRef> result = new HashMap<>();
        for (List<String> chunk : chunks(keys)) {
            creatures.findByNameKeys(chunk).forEach(found -> result.putIfAbsent(nameKey(found.name()), found));
        }
        return result;
    }

    private Map<String, Coordinates> existingCoordinates(List<BookCreature> candidates) {
        Set<Double> xs = new LinkedHashSet<>();
        candidates.forEach(c -> xs.add(c.getCoordinates().getX()));
        Map<String, Coordinates> result = new HashMap<>();
        for (List<Double> chunk : chunks(xs)) {
            related.findCoordinatesByXIn(chunk).forEach(found -> result.putIfAbsent(coordinatesKey(found), found));
        }
        return result;
    }

    private Map<BookCreatureType, MagicCity> existingCapitals(List<BookCreature> candidates) {
        Set<BookCreatureType> governors = new LinkedHashSet<>();
        candidates.stream().map(BookCreature::getCreatureLocation)
                .filter(city -> Boolean.TRUE.equals(city.getCapital()))
                .forEach(city -> governors.add(city.getGovernor()));
        Map<BookCreatureType, MagicCity> result = new EnumMap<>(BookCreatureType.class);
        related.findCapitals(governors).forEach(found -> result.putIfAbsent(found.getGovernor(), found));
        return result;
    }

    private static String nameKey(String name) {
        return name == null ? null : name.trim().toLowerCase(Locale.ROOT);
    }

    private static String coordinatesKey(Coordinates coordinates) {
        double x = coordinates.getX() + 0.0;
        float y = coordinates.getY() + 0.0f;
        return x + ";" + y;
    }

    private static String nameTaken(CreatureRef existing) {
        return "Персонаж с именем «" + existing.name() + "» уже существует (#" + existing.id()
                + "). Имена персонажей должны быть уникальны без учёта регистра.";
    }

    private static String coordinatesTaken(Coordinates existing) {
        return "Координаты (" + existing.getX() + "; " + existing.getY() + ") уже существуют (#" + existing.getId()
                + "). Выберите их как существующие или задайте другие значения.";
    }

    private static String capitalTaken(MagicCity existing) {
        return "У правителя " + existing.getGovernor() + " уже есть столица: город #" + existing.getId()
                + " «" + existing.getName() + "». У каждого правителя может быть только одна столица.";
    }

    private static <T> List<List<T>> chunks(Collection<T> items) {
        List<T> all = new ArrayList<>(items);
        List<List<T>> result = new ArrayList<>();
        for (int i = 0; i < all.size(); i += CHUNK) {
            result.add(all.subList(i, Math.min(all.size(), i + CHUNK)));
        }
        return result;
    }
}
