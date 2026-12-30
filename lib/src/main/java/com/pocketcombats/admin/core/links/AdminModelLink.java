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

    // The SpEL variable holding the target's registered model in a link representation
    static final String MODEL_VARIABLE = "model";
}
