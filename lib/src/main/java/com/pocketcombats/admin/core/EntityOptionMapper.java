package com.pocketcombats.admin.core;

import com.pocketcombats.admin.core.filter.ModelFilterOption;
import com.pocketcombats.admin.core.formatter.ValueFormatter;
import com.pocketcombats.admin.data.form.AdminSelectOption;
import com.pocketcombats.admin.widget.Option;

/**
 * Maps a relation target entity to the string id / display label pair used by option-producing
 * widgets (selects, multiselects, filters, autocomplete).
 */
public class EntityOptionMapper {

    private final EntityIdConverter idConverter;
    private final ValueFormatter valueFormatter;

    public EntityOptionMapper(EntityIdConverter idConverter, ValueFormatter valueFormatter) {
        this.idConverter = idConverter;
        this.valueFormatter = valueFormatter;
    }

    /**
     * The entity's display label, per the field's configured representation.
     */
    public String label(Object entity) {
        return valueFormatter.format(entity);
    }

    /**
     * The entity as a selectable option: its string id and {@link #label label}.
     */
    public Option toOption(Object entity) {
        return new Option(idConverter.stringId(entity), label(entity));
    }

    /**
     * The entity as an autocomplete option.
     */
    public AdminSelectOption toSelectOption(Object entity) {
        return new AdminSelectOption(idConverter.stringId(entity), label(entity));
    }

    /**
     * The entity as a list filter option.
     */
    public ModelFilterOption toFilterOption(Object entity) {
        return new ModelFilterOption(label(entity), idConverter.stringId(entity));
    }
}
