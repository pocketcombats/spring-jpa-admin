package com.pocketcombats.admin.core;

import com.pocketcombats.admin.AdminModelPermissions;
import com.pocketcombats.admin.core.action.AdminModelAction;
import com.pocketcombats.admin.core.filter.AdminModelFilter;
import com.pocketcombats.admin.core.links.AdminModelLink;
import com.pocketcombats.admin.core.search.SearchPredicateFactory;
import com.pocketcombats.admin.core.uniqueness.AdminUniqueConstraint;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Represents a registered admin model in the system.
 * <p>
 * This record encapsulates all the configuration and metadata for an admin model,
 * including its entity details, fields, actions, permissions, and more. It is created
 * during application startup by processing classes annotated with {@link com.pocketcombats.admin.AdminModel}.
 *
 * @param modelName              unique name of the model, used for identification in URLs and API calls
 * @param adminModel             instance of the class annotated with {@link com.pocketcombats.admin.AdminModel},
 *                               or null if the annotation is placed directly on the entity
 * @param priority               priority of the model, used for ordering in the UI;
 *                               higher priority models appear before lower priority models
 * @param label                  display label for the model, shown in the UI
 * @param entityDetails          details about the entity class associated with this model
 * @param insertable             whether new entities of this model can be created
 * @param updatable              whether existing entities of this model can be updated
 * @param pageSize               number of entities to display per page in the list view
 * @param listFields             fields to display in the list view
 * @param defaultOrder           default order for the list view, or null if no default order is specified
 * @param searchPredicateFactory factory for creating search predicates, or null if search is not supported
 * @param filters                filters available for this model list view
 * @param fieldsets              fieldsets for the form view, grouping fields into logical sections
 * @param links                  links to other models
 * @param actions                actions that can be performed on entities of this model
 * @param uniqueConstraints      unique constraints for this model, used for validation on admin site side
 * @param permissions            permissions required for different actions on this model;
 *                               defines who can view, edit, or create entities of this model
 */
public record AdminRegisteredModel(
        String modelName,
        @Nullable Object adminModel,
        int priority,
        String label,
        RegisteredEntityDetails entityDetails,
        boolean insertable,
        boolean updatable,
        int pageSize,
        List<AdminModelListField> listFields,
        @Nullable String defaultOrder,
        @Nullable SearchPredicateFactory searchPredicateFactory,
        List<AdminModelFilter> filters,
        List<AdminModelFieldset> fieldsets,
        List<AdminModelLink> links,
        Map<String, AdminModelAction> actions,
        List<AdminUniqueConstraint> uniqueConstraints,
        AdminModelPermissions permissions
) {

    /**
     * The named form field, searched across all fieldsets.
     */
    public Optional<AdminModelField> findFormField(String fieldName) {
        return fieldsets.stream()
                .flatMap(fieldset -> fieldset.fields().stream())
                .filter(field -> field.name().equals(fieldName))
                .findFirst();
    }
}
