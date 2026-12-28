package com.pocketcombats.admin.util;

import java.util.Comparator;

public class ModelNameUtils {

    /**
     * Orders the names an entity is registered under, primary first: the default name (the entity's
     * simple class name), then custom names lexicographically.
     */
    public static Comparator<String> primaryFirst(Class<?> entityClass) {
        String defaultName = entityClass.getSimpleName();
        return Comparator.comparing((String name) -> !name.equals(defaultName))
                .thenComparing(Comparator.naturalOrder());
    }
}
