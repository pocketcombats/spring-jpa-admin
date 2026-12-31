package com.pocketcombats.admin.core.links;

import com.pocketcombats.admin.core.formatter.SpelExpressionFormatter;
import org.jspecify.annotations.Nullable;

public record AdminModelLink(
        @Nullable String label,
        Class<?> target,
        LinkPredicateFactory predicateFactory,
        int preview,
        @Nullable SpelExpressionFormatter formatter,
        @Nullable String order,
        @Nullable LinkOrderFactory orderFactory
) {

    // The SpEL variable holding the target's admin model instance in a link representation
    static final String MODEL_VARIABLE = "model";

    /**
     * Whether the representation refers to the target's admin model instance.
     */
    public boolean usesTargetAdminModel() {
        return formatter != null && formatter.usesVariable(MODEL_VARIABLE);
    }
}
