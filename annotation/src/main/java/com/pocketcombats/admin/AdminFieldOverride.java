package com.pocketcombats.admin;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Applies {@link AdminField @AdminField} settings to an entity attribute by name, from
 * {@link AdminModel#fieldOverrides()}. This keeps the entity itself free of admin annotations,
 * which is typically wanted together with an externalized admin model class.
 */
@Target({})
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminFieldOverride {

    /**
     * Name of the model field to customize.
     */
    String name();

    /**
     * The field settings to apply.
     */
    AdminField field();
}
