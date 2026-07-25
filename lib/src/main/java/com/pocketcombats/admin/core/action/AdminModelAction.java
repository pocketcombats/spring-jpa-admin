package com.pocketcombats.admin.core.action;

import com.pocketcombats.admin.core.AdminRegisteredModel;
import jakarta.persistence.EntityManager;

import java.util.List;

/**
 * A site-wide bulk action, offered on every model's list view. Implementations registered as
 * Spring beans are picked up automatically; the default "delete" action
 * ({@link DefaultDeleteAction}) is one. When several registered actions share an id, the one with
 * the lower {@code @Order} wins. Models opt out of an action via
 * {@link com.pocketcombats.admin.AdminModel#disableActions()}.
 */
public interface AdminModelAction {

    /**
     * Action id, used in action URLs and matched by {@code disableActions}.
     */
    String getId();

    /**
     * Label shown in the list view actions dropdown.
     * Can be a localization key or plain text.
     */
    String getLabel();

    /**
     * Confirmation prompt text.
     * Can be a localization key or plain text.
     */
    String getDescription();

    /**
     * Performs the action on the selected entities. The entities are already managed, and the
     * call runs inside the surrounding transaction.
     */
    void run(EntityManager em, AdminRegisteredModel model, List<?> entities);
}
