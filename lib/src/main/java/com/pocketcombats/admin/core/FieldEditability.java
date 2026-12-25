package com.pocketcombats.admin.core;

import com.pocketcombats.admin.core.permission.AdminPermissionService;

/**
 * Whether a form field accepts input from the current user: the one rule the forms and the options endpoint share.
 */
final class FieldEditability {

    private final AdminPermissionService permissionService;

    FieldEditability(AdminPermissionService permissionService) {
        this.permissionService = permissionService;
    }

    /**
     * Whether the field takes input from the current user in the given form.
     */
    boolean isEditable(AdminRegisteredModel model, AdminModelField field, FormAction action) {
        return switch (action) {
            case CREATE -> model.insertable() && field.insertable() && permissionService.canCreate(model);
            case UPDATE -> model.updatable() && field.updatable() && permissionService.canEdit(model);
        };
    }
}
