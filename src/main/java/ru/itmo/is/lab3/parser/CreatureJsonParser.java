package ru.itmo.is.lab3.parser;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonException;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonStructure;
import jakarta.json.JsonValue;
import jakarta.json.stream.JsonParsingException;
import ru.itmo.is.lab3.domain.BookCreatureType;
import ru.itmo.is.lab3.dto.BookCreatureDto;
import ru.itmo.is.lab3.dto.CoordinatesDto;
import ru.itmo.is.lab3.dto.MagicCityDto;
import ru.itmo.is.lab3.dto.RingDto;
import ru.itmo.is.lab3.exception.ValidationException;

import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@ApplicationScoped
public class CreatureJsonParser {

    public static final int MAX_ERRORS = 50;

    private static final Set<String> CREATURE_FIELDS = Set.of("name", "age", "creatureType", "attackLevel",
            "defenseLevel", "coordinates", "creatureLocation", "ring");
    private static final Set<String> COORDINATES_FIELDS = Set.of("x", "y");
    private static final Set<String> CITY_FIELDS = Set.of("name", "area", "population", "establishmentDate",
            "governor", "capital", "populationDensity");
    private static final Set<String> RING_FIELDS = Set.of("name", "weight");
    private static final Set<String> GENERATED_FIELDS = Set.of("id", "creationDate", "version");

    public List<BookCreatureDto> parseFile(byte[] content, int maxRecords) {
        JsonStructure root = read(decode(content));
        if (!(root instanceof JsonArray array)) {
            throw invalid("Корнем файла должен быть JSON-массив записей: [ {...}, {...} ]");
        }
        if (array.isEmpty()) {
            throw invalid("Файл не содержит ни одной записи");
        }
        if (array.size() > maxRecords) {
            throw invalid("В файле " + array.size() + " записей, допускается не более " + maxRecords);
        }
        Errors errors = new Errors();
        List<BookCreatureDto> result = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            String prefix = "Запись №" + (i + 1) + ": ";
            JsonValue item = array.get(i);
            if (item.getValueType() != JsonValue.ValueType.OBJECT) {
                errors.add(prefix + "ожидается JSON-объект");
                continue;
            }
            result.add(readCreature(item.asJsonObject(), prefix, errors));
        }
        errors.throwIfAny();
        return result;
    }

    public BookCreatureDto parseCreature(String body) {
        JsonStructure root = read(body == null ? "" : body);
        if (!(root instanceof JsonObject object)) {
            throw invalid("Тело запроса должно быть JSON-объектом");
        }
        Errors errors = new Errors();
        BookCreatureDto dto = readCreature(object, "", errors);
        errors.throwIfAny();
        return dto;
    }

    private BookCreatureDto readCreature(JsonObject o, String prefix, Errors errors) {
        Fields f = new Fields(o, prefix, "", errors);
        f.checkKeys(CREATURE_FIELDS);
        String name = f.string("name");
        Integer age = f.integer("age", true);
        BookCreatureType type = f.enumValue("creatureType", BookCreatureType.class);
        Integer attack = f.integer("attackLevel", false);
        Float defense = f.float32("defenseLevel");

        JsonObject co = f.object("coordinates", true);
        CoordinatesDto coordinates = co == null ? null : readCoordinates(new Fields(co, prefix, "coordinates.", errors));
        JsonObject ci = f.object("creatureLocation", true);
        MagicCityDto city = ci == null ? null : readCity(new Fields(ci, prefix, "creatureLocation.", errors));
        JsonObject ri = f.object("ring", false);
        RingDto ring = ri == null ? null : readRing(new Fields(ri, prefix, "ring.", errors));

        BookCreatureDto creature = new BookCreatureDto();
        creature.setName(name);
        creature.setAge(age);
        creature.setCreatureType(type);
        creature.setAttackLevel(attack);
        creature.setDefenseLevel(defense);
        creature.setCoordinates(coordinates);
        creature.setCreatureLocation(city);
        creature.setRing(ring);
        return creature;
    }

    private CoordinatesDto readCoordinates(Fields f) {
        f.checkKeys(COORDINATES_FIELDS);
        CoordinatesDto coordinates = new CoordinatesDto();
        coordinates.setX(f.float64("x"));
        coordinates.setY(f.float32("y"));
        return coordinates;
    }

    private MagicCityDto readCity(Fields f) {
        f.checkKeys(CITY_FIELDS);
        MagicCityDto city = new MagicCityDto();
        city.setName(f.string("name"));
        city.setArea(f.float64("area"));
        city.setPopulation(f.int64("population"));
        city.setEstablishmentDate(f.date("establishmentDate"));
        city.setGovernor(f.enumValue("governor", BookCreatureType.class));
        city.setCapital(f.bool("capital"));
        city.setPopulationDensity(f.integer("populationDensity", false));
        return city;
    }

    private RingDto readRing(Fields f) {
        f.checkKeys(RING_FIELDS);
        RingDto ring = new RingDto();
        ring.setName(f.string("name"));
        ring.setWeight(f.integer("weight", true));
        return ring;
    }

    private static String decode(byte[] content) {
        if (content == null || content.length == 0) {
            throw invalid("Файл пустой");
        }
        int offset = content.length >= 3 && (content[0] & 0xFF) == 0xEF && (content[1] & 0xFF) == 0xBB
                && (content[2] & 0xFF) == 0xBF ? 3 : 0;
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content, offset, content.length - offset))
                    .toString();
        } catch (CharacterCodingException e) {
            throw invalid("Файл должен быть в кодировке UTF-8");
        }
    }

    private static JsonStructure read(String text) {
        if (text.isBlank()) {
            throw invalid("Пустой JSON");
        }
        try (JsonReader reader = Json.createReader(new StringReader(text))) {
            return reader.read();
        } catch (JsonParsingException e) {
            var loc = e.getLocation();
            String where = loc == null ? "" : " (строка " + loc.getLineNumber() + ", столбец " + loc.getColumnNumber() + ")";
            throw invalid("Некорректный JSON" + where + ": " + e.getMessage());
        } catch (JsonException e) {
            throw invalid("Некорректный JSON: " + e.getMessage());
        }
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(message);
    }

    private static final class Errors {
        private final List<String> list = new ArrayList<>();
        private int skipped;

        void add(String message) {
            if (list.size() < MAX_ERRORS) {
                list.add(message);
            } else {
                skipped++;
            }
        }

        void throwIfAny() {
            if (list.isEmpty()) {
                return;
            }
            List<String> all = new ArrayList<>(list);
            if (skipped > 0) {
                all.add("…и ещё ошибок: " + skipped);
            }
            throw new ValidationException(all);
        }
    }

    private static final class Fields {
        private final JsonObject o;
        private final String prefix;
        private final String path;
        private final Errors errors;

        Fields(JsonObject o, String prefix, String path, Errors errors) {
            this.o = o;
            this.prefix = prefix;
            this.path = path;
            this.errors = errors;
        }

        void checkKeys(Set<String> allowed) {
            for (String key : o.keySet()) {
                if (allowed.contains(key)) {
                    continue;
                }
                if (path.isEmpty() && GENERATED_FIELDS.contains(key)) {
                    error(key, "задавать нельзя: значение генерируется автоматически");
                } else {
                    error(key, "неизвестное поле; допустимые поля: " + String.join(", ", allowed.stream().sorted().toList()));
                }
            }
        }

        String string(String key) {
            JsonValue v = value(key);
            if (v == null) return null;
            if (v.getValueType() != JsonValue.ValueType.STRING) {
                error(key, "должно быть строкой");
                return null;
            }
            return ((JsonString) v).getString();
        }

        Integer integer(String key, boolean required) {
            BigDecimal n = number(key, required);
            if (n == null) return null;
            try {
                return n.intValueExact();
            } catch (ArithmeticException e) {
                error(key, n.stripTrailingZeros().scale() > 0
                        ? "должно быть целым числом" : "выходит за пределы допустимого диапазона (int)");
                return null;
            }
        }

        Long int64(String key) {
            BigDecimal n = number(key, false);
            if (n == null) return null;
            try {
                return n.longValueExact();
            } catch (ArithmeticException e) {
                error(key, n.stripTrailingZeros().scale() > 0
                        ? "должно быть целым числом" : "выходит за пределы допустимого диапазона (long)");
                return null;
            }
        }

        Double float64(String key) {
            BigDecimal n = number(key, false);
            if (n == null) return null;
            double d = n.doubleValue();
            if (Double.isInfinite(d)) {
                error(key, "слишком большое по модулю число");
                return null;
            }
            return d;
        }

        Float float32(String key) {
            BigDecimal n = number(key, false);
            if (n == null) return null;
            float f = n.floatValue();
            if (Float.isInfinite(f)) {
                error(key, "слишком большое по модулю число (float)");
                return null;
            }
            return f;
        }

        Boolean bool(String key) {
            JsonValue v = value(key);
            if (v == null) return null;
            if (v == JsonValue.TRUE) return Boolean.TRUE;
            if (v == JsonValue.FALSE) return Boolean.FALSE;
            error(key, "должно быть true или false");
            return null;
        }

        LocalDate date(String key) {
            String s = string(key);
            if (s == null) return null;
            try {
                return LocalDate.parse(s.trim());
            } catch (DateTimeParseException e) {
                error(key, "дата должна быть в формате ГГГГ-ММ-ДД, получено «" + s + "»");
                return null;
            }
        }

        <E extends Enum<E>> E enumValue(String key, Class<E> type) {
            String s = string(key);
            if (s == null) return null;
            try {
                return Enum.valueOf(type, s.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                String allowed = Arrays.stream(type.getEnumConstants()).map(Enum::name)
                        .collect(Collectors.joining(", "));
                error(key, "недопустимое значение «" + s + "»; допустимые: " + allowed);
                return null;
            }
        }

        JsonObject object(String key, boolean required) {
            JsonValue v = value(key);
            if (v == null) {
                if (required) error(key, "обязательное поле");
                return null;
            }
            if (v.getValueType() != JsonValue.ValueType.OBJECT) {
                error(key, "должно быть JSON-объектом");
                return null;
            }
            return v.asJsonObject();
        }

        private BigDecimal number(String key, boolean required) {
            JsonValue v = value(key);
            if (v == null) {
                if (required) error(key, "обязательное поле");
                return null;
            }
            if (v.getValueType() != JsonValue.ValueType.NUMBER) {
                error(key, "должно быть числом");
                return null;
            }
            return ((JsonNumber) v).bigDecimalValue();
        }

        private JsonValue value(String key) {
            JsonValue v = o.get(key);
            return v == null || v.getValueType() == JsonValue.ValueType.NULL ? null : v;
        }

        private void error(String key, String message) {
            String field = "поле «" + path + key + "» ";
            errors.add(prefix.isEmpty() ? capitalize(field) + message : prefix + field + message);
        }

        private static String capitalize(String s) {
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
    }
}
