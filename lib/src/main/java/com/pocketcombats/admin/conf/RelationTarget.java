package com.pocketcombats.admin.conf;

import com.pocketcombats.admin.core.search.SearchPredicateFactory;
import org.jspecify.annotations.Nullable;

/**
 * What a relation field knows about its target entity: the name of the primary model (the one
 * {@link com.pocketcombats.admin.core.AdminModelRegistry#findByEntityClass AdminModelRegistry.findByEntityClass}
 * resolves to) and the search factory of the first searchable registration, if any.
 */
/* package */ record RelationTarget(
        String modelName,
        @Nullable SearchPredicateFactory search
) {
}
