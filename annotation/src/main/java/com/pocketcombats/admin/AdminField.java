package com.pocketcombats.admin;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Customizes how a single model field is presented in the admin list view and edit form.
 * <p>
 * Besides entity attributes, may annotate methods to define computed, read-only custom fields
 * referenced by name from {@link AdminModel#listFields()}: a no-arg getter on the entity, or —
 * on an externalized admin model class — a method taking the entity as its single parameter.
 * <p>
 * To customize an entity attribute without annotating the entity itself, use
 * {@link AdminModel#fieldOverrides()}.
 */
@Target({ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AdminField {

    /**
     * Sentinel for {@link #maxPreloadedOptions()}: inherit the model-wide
     * {@code spring.jpa-admin.max-preloaded-options} setting.
     */
    int INHERIT = Integer.MIN_VALUE;

    /**
     * Custom label for this field.
     * Can be a localization key or plain text.
     */
    String label() default "";

    /**
     * Form field description.
     * Can be a localization key or plain text.
     */
    String description() default "";

    /**
     * Override the default display value for entity’s fields that are empty (null, empty string, etc.).
     * The default value is — (a dash).
     */
    String emptyValue() default "—";

    /**
     * Set to {@code false} to force model field to be non-insertable.
     */
    boolean insertable() default true;

    /**
     * Set to {@code false} to force model field to be non-updatable.
     */
    boolean updatable() default true;

    /**
     * Set to {@code false} to force model field to be not null.
     */
    boolean nullable() default true;

    /**
     * If field should be a raw id input instead of select.
     */
    boolean rawId() default false;

    /**
     * Per-field override of {@code spring.jpa-admin.max-preloaded-options}: the most options this
     * field preloads into a {@code <select>}.
     * When the target has more rows than this, the field renders as a searchable autocomplete if
     * it can; otherwise it preloads the first N (always keeping the current selection) and shows
     * a "more exist" note.
     * Autocomplete requires the target to be a registered admin model with
     * {@link AdminModel#searchFields()}; fields rendered by a custom {@link #template()} and
     * composite identifiers can't autocomplete.
     * Defaults to {@link #INHERIT}, which inherits the model-wide setting; any other value
     * overrides it. {@code 0} always autocompletes when possible; a negative value (such as
     * {@code -1}) opts out entirely — an uncapped {@code <select>}, never an autocomplete.
     */
    int maxPreloadedOptions() default INHERIT;

    /**
     * Indicates that field is sortable.
     * Only entity fields included in {@link AdminModel#listFields()} can be sortable.
     */
    boolean sortable() default false;

    /**
     * Optional custom path to sort this field by.
     * Implicitly enables {@link #sortable()}.
     */
    String sortBy() default "";

    /**
     * Custom Thymeleaf fragment rendering this form field. Built-in widgets:
     * {@code admin/widget/checkbox}, {@code admin/widget/embedded}, {@code admin/widget/multiselect},
     * {@code admin/widget/multiselect_checkboxes}, {@code admin/widget/select},
     * {@code admin/widget/text}, {@code admin/widget/textarea}, {@code admin/widget/toone},
     * {@code admin/widget/temporal}.
     */
    String template() default "";

    /**
     * Representation formatter to for this field in {@code SpEL} format.
     * Typically used by list view and relational form fields.
     * Defaults to calling {@code toString()}.
     *
     * @see <a href="https://docs.spring.io/spring-framework/docs/3.0.x/reference/expressions.html">SpEL documentation</a>
     */
    String representation() default "";
}
