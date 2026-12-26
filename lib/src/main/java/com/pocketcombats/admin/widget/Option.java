package com.pocketcombats.admin.widget;

import org.jspecify.annotations.Nullable;

import java.io.Serializable;

public record Option(
        String id,
        @Nullable String label,
        boolean localize
) implements Serializable {

    /**
     * The "none" choice offered by optional select widgets.
     */
    public static final Option EMPTY = new Option("", "spring-jpa-admin.choice.empty", true);

    public Option(String id, @Nullable String label) {
        this(id, label, false);
    }
}
