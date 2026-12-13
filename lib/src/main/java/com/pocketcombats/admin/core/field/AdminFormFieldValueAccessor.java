package com.pocketcombats.admin.core.field;

import org.jspecify.annotations.Nullable;

import java.util.Map;

public interface AdminFormFieldValueAccessor {

    String getName();

    String getDefaultTemplate();

    Class<?> getReaderJavaType();

    /**
     * The type this accessor writes, or {@link Void#TYPE} when the field is not writable.
     * Use {@link #isWritable()}, not a comparison against this value.
     */
    Class<?> getWriterJavaType();

    /**
     * Whether submitted values can be bound into the field.
     * <p>
     * Returns {@code false} for: <ul>
     * <li>a field configured neither insertable nor updatable;</li>
     * <li>a computed field without a matching setter: an entity getter that isn't a JPA attribute,
     * or a reader method on the admin model;</li>
     * <li>the inverse ({@code mappedBy}) side of a to-many relation: it is bound in place, so changes
     * never reach the owning side.</li>
     * </ul>
     */
    boolean isWritable();

    /**
     * Returned value is not necessarily of type equal to {@link #getReaderJavaType()}.
     */
    @Nullable Object readValue(Object instance);

    /**
     * Data for the field's widget template, only what displaying the current value needs.
     *
     * @param instance the edited entity; a fresh one in the create form
     * @param readonly whether the current user can't change the value in this form, as decided by the service from
     *                 field and model configuration and permissions (so, unlike {@link #isWritable()}, it can vary
     *                 per request)
     */
    Map<String, ? extends @Nullable Object> getModelAttributes(Object instance, boolean readonly);
}
