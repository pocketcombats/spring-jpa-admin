package com.pocketcombats.admin.core.field;

import com.pocketcombats.admin.core.property.AdminModelPropertyReader;
import com.pocketcombats.admin.core.property.AdminModelPropertyWriter;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.BindingResult;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.Temporal;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Binds {@code java.time} attributes to native HTML date and time inputs, exchanging values in the
 * ISO formats those inputs use, whatever template renders the field.
 * {@link Instant} and unset {@link OffsetDateTime}/{@link ZonedDateTime} values use
 * the server zone given to the constructor; existing offset or zoned values keep their stored offset or
 * zone when edited.
 */
public class TemporalFormFieldValueAccessor extends AbstractFormFieldValueAccessor
        implements AdminFormFieldSingularValueAccessor {

    private static final Logger LOG = LoggerFactory.getLogger(TemporalFormFieldValueAccessor.class);

    private static final Map<Class<? extends Temporal>, Kind> KINDS = Arrays.stream(Kind.values())
            .collect(Collectors.toUnmodifiableMap(kind -> kind.type, Function.identity()));

    private final Kind kind;
    private final boolean optional;
    private final ZoneId serverZone;

    public TemporalFormFieldValueAccessor(
            String name,
            boolean optional,
            ZoneId serverZone,
            AdminModelPropertyReader reader,
            @Nullable AdminModelPropertyWriter writer
    ) {
        super(name, reader, writer);

        Class<?> type = reader.getJavaType();
        Kind kind = KINDS.get(type);
        if (kind == null) {
            throw new IllegalArgumentException("Unsupported temporal type: " + type.getName());
        }
        if (writer != null && !writer.getJavaType().isAssignableFrom(type)) {
            throw new IllegalArgumentException(
                    "Writer type " + writer.getJavaType().getName()
                            + " is incompatible with temporal type " + type.getName()
            );
        }

        this.kind = kind;
        this.optional = optional;
        this.serverZone = serverZone;
    }

    /**
     * Whether the type has a native HTML temporal input. Other temporal types stay on the text
     * widget and the {@code ConversionService}.
     */
    public static boolean supports(Class<?> type) {
        return KINDS.containsKey(type);
    }

    @Override
    public String getDefaultTemplate() {
        return "admin/widget/temporal";
    }

    @Override
    public String readValue(Object instance) {
        Object local = toLocal(getReader().getValue(instance));
        return local == null ? "" : local.toString();
    }

    @Override
    public void setValue(Object instance, @Nullable String value, BindingResult bindingResult) {
        String submitted = StringUtils.trimToEmpty(value);
        if (submitted.isEmpty()) {
            if (optional) {
                getWriter().setValue(instance, null);
            } else {
                bindingResult.rejectValue(getName(), "jakarta.validation.constraints.NotNull.message");
            }
            return;
        }

        Object submittedLocal;
        try {
            submittedLocal = parseLocal(submitted);
        } catch (DateTimeParseException e) {
            LOG.debug("Failed to parse value for field {}", getName(), e);
            bindingResult.rejectValue(getName(), "spring-jpa-admin.validation.constraints.ValidValue.message");
            return;
        }

        Object current = getReader().getValue(instance);
        // An untouched input submits the rendered value back, though not necessarily the same string
        // (11:00, 11:00:00, 11:00:00.000); skipping the write keeps what the input cannot express:
        // sub-second precision, the stored offset or zone
        if (submittedLocal.equals(toLocal(current))) {
            return;
        }
        getWriter().setValue(instance, toStored(submittedLocal, current));
    }

    @Override
    public Map<String, Object> getModelAttributes(Object instance, boolean readonly) {
        Map<String, Object> attributes = new LinkedHashMap<>(3);
        attributes.put("_inputType", kind.inputType);
        if (kind.step != null) {
            attributes.put("_step", kind.step);
        }
        String zone = zoneLabel(instance);
        if (zone != null) {
            attributes.put("_zone", zone);
        }
        return Collections.unmodifiableMap(attributes);
    }

    // Normalized the way native inputs expect: no sub-second part (step="1" rejects it);
    // toString() then drops zero seconds as well
    private @Nullable Object toLocal(@Nullable Object value) {
        if (value == null) {
            return null;
        }
        return switch (kind) {
            case DATE, MONTH -> value;
            case TIME -> ((LocalTime) value).truncatedTo(ChronoUnit.SECONDS);
            case DATE_TIME -> ((LocalDateTime) value).truncatedTo(ChronoUnit.SECONDS);
            case INSTANT -> LocalDateTime.ofInstant((Instant) value, serverZone).truncatedTo(ChronoUnit.SECONDS);
            case OFFSET_DATE_TIME -> ((OffsetDateTime) value).toLocalDateTime().truncatedTo(ChronoUnit.SECONDS);
            case ZONED_DATE_TIME -> ((ZonedDateTime) value).toLocalDateTime().truncatedTo(ChronoUnit.SECONDS);
        };
    }

    // ISO parsers accept every form native inputs submit: 11:00, 11:00:30, 11:00:30.5
    private Object parseLocal(String submitted) {
        return switch (kind) {
            case DATE -> LocalDate.parse(submitted);
            case TIME -> LocalTime.parse(submitted);
            case MONTH -> YearMonth.parse(submitted);
            case DATE_TIME, INSTANT, OFFSET_DATE_TIME, ZONED_DATE_TIME -> LocalDateTime.parse(submitted);
        };
    }

    // An existing value keeps its offset or zone; a new one takes serverZone. A local time is ambiguous
    // in a zone's DST fall-back hour: preferring the current offset keeps the same occurrence.
    private Object toStored(Object local, @Nullable Object current) {
        return switch (kind) {
            case DATE, TIME, MONTH, DATE_TIME -> local;
            case INSTANT -> toInstant((LocalDateTime) local, (Instant) current);
            case OFFSET_DATE_TIME -> toOffsetDateTime((LocalDateTime) local, (OffsetDateTime) current);
            case ZONED_DATE_TIME -> toZonedDateTime((LocalDateTime) local, (ZonedDateTime) current);
        };
    }

    private Instant toInstant(LocalDateTime local, @Nullable Instant current) {
        ZoneOffset currentOffset = current == null ? null : serverZone.getRules().getOffset(current);
        return ZonedDateTime.ofLocal(local, serverZone, currentOffset).toInstant();
    }

    private OffsetDateTime toOffsetDateTime(LocalDateTime local, @Nullable OffsetDateTime current) {
        if (current == null) {
            return local.atZone(serverZone).toOffsetDateTime();
        }
        return local.atOffset(current.getOffset());
    }

    private ZonedDateTime toZonedDateTime(LocalDateTime local, @Nullable ZonedDateTime current) {
        if (current == null) {
            return local.atZone(serverZone);
        }
        return ZonedDateTime.ofLocal(local, current.getZone(), current.getOffset());
    }

    private @Nullable String zoneLabel(Object instance) {
        ZoneId zone = switch (kind) {
            case DATE, TIME, MONTH, DATE_TIME -> null;
            case INSTANT -> serverZone;
            case OFFSET_DATE_TIME -> {
                OffsetDateTime current = (OffsetDateTime) getReader().getValue(instance);
                yield current == null ? serverZone : current.getOffset();
            }
            case ZONED_DATE_TIME -> {
                ZonedDateTime current = (ZonedDateTime) getReader().getValue(instance);
                yield current == null ? serverZone : current.getZone();
            }
        };
        return zone == null ? null : describe(zone);
    }

    private static String describe(ZoneId zone) {
        if (!(zone instanceof ZoneOffset)) {
            return zone.getId();
        }
        return ZoneOffset.UTC.equals(zone) ? "UTC" : "UTC" + zone.getId();
    }

    private enum Kind {

        DATE(LocalDate.class, "date", null),
        TIME(LocalTime.class, "time", 1),
        DATE_TIME(LocalDateTime.class, "datetime-local", 1),
        MONTH(YearMonth.class, "month", null),
        INSTANT(Instant.class, "datetime-local", 1),
        OFFSET_DATE_TIME(OffsetDateTime.class, "datetime-local", 1),
        ZONED_DATE_TIME(ZonedDateTime.class, "datetime-local", 1);

        private final Class<? extends Temporal> type;
        private final String inputType;
        // In seconds: native time/datetime-local inputs offer seconds only when step is finer than
        // the default minute
        private final @Nullable Integer step;

        Kind(Class<? extends Temporal> type, String inputType, @Nullable Integer step) {
            this.type = type;
            this.inputType = inputType;
            this.step = step;
        }
    }
}
