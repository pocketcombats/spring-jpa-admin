package com.pocketcombats.admin.core;

import com.pocketcombats.admin.util.ConversionUtils;
import jakarta.persistence.EntityManager;
import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.ConversionService;

import java.util.Objects;

/**
 * Round-trips entity identifiers through their string form.
 * Id types are converted with the application's {@link ConversionService}, so custom id types work as long as a
 * converter to and from {@code String} is registered.
 */
public class EntityIdConverter {

    private final EntityManager em;
    private final ConversionService conversionService;

    public EntityIdConverter(EntityManager em, ConversionService conversionService) {
        this.em = em;
        this.conversionService = conversionService;
    }

    /**
     * Resolves the identifier of a managed entity and converts it to its string form.
     */
    public String stringId(Object entity) {
        Object id = em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
        return Objects.requireNonNull(conversionService.convert(id, String.class));
    }

    /**
     * The identifier the string denotes, or {@code null} when it isn't a well-formed id of {@code idType}.
     */
    public <T> @Nullable T parseId(Class<T> idType, String stringId) {
        return ConversionUtils.tryConvert(conversionService, stringId, idType);
    }
}
