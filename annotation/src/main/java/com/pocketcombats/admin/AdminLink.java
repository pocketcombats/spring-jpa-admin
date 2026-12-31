package com.pocketcombats.admin;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({})
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminLink {

    /**
     * Optional custom label.
     * Will be picked up from registered admin model if no custom label provided.
     */
    String label() default "";

    /**
     * Target entity.
     * Must be a registered admin model, otherwise the link is not shown.
     */
    Class<?> target();

    /**
     * The field that owns the relationship on the {@link #target()} class' side.
     */
    String mappedBy() default "";

    /**
     * Number of entities to preview directly in the "links" block on the form page.
     */
    int preview() default 0;

    /**
     * Representation formatter for this relation in {@code SpEL} format, with the target entity as the root object.
     * If representation is not set, first entry from the {@code listFields} of the target model will be used.
     */
    String representation() default "";

    /**
     * Optional sort field.
     * May begin with "-" (minus) for descending order.
     */
    String sortBy() default "";
}
