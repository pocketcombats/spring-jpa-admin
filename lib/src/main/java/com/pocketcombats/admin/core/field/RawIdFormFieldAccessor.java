package com.pocketcombats.admin.core.field;

import com.pocketcombats.admin.core.EntityIdConverter;
import com.pocketcombats.admin.core.property.AdminModelPropertyReader;
import com.pocketcombats.admin.core.property.AdminModelPropertyWriter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.IdentifiableType;
import jakarta.persistence.metamodel.SingularAttribute;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.validation.BindingResult;

import java.util.Collections;
import java.util.Map;

public class RawIdFormFieldAccessor extends AbstractFormFieldValueAccessor
        implements AdminFormFieldSingularValueAccessor {

    private final EntityManager em;
    private final EntityIdConverter idConverter;
    private final boolean optional;

    private final SingularAttribute<?, ?> attribute;
    private final Class<?> attributeIdType;

    public RawIdFormFieldAccessor(
            EntityManager em,
            EntityIdConverter idConverter,
            Attribute<?, ?> attribute,
            boolean optional,
            AdminModelPropertyReader reader,
            @Nullable AdminModelPropertyWriter writer
    ) {
        super(attribute.getName(), reader, writer);

        this.em = em;
        this.idConverter = idConverter;
        this.optional = optional;

        this.attribute = (SingularAttribute<?, ?>) attribute;
        this.attributeIdType = ((IdentifiableType<?>) this.attribute.getType()).getIdType().getJavaType();
    }

    @Override
    public String getDefaultTemplate() {
        return "admin/widget/text";
    }

    @Override
    public Map<String, Object> getModelAttributes(Object instance, boolean readonly) {
        return Collections.emptyMap();
    }

    @Override
    public Object readValue(Object instance) {
        Object reference = getReader().getValue(instance);
        return reference == null ? "" : idConverter.stringId(reference);
    }

    @Override
    public void setValue(Object instance, @Nullable String value, BindingResult bindingResult) {
        if (StringUtils.isBlank(value)) {
            if (optional) {
                getWriter().setValue(instance, null);
            } else {
                bindingResult.rejectValue(getName(), "jakarta.validation.constraints.NotNull.message");
            }
            return;
        }
        Object id = idConverter.parseId(attributeIdType, value);
        Object reference = id == null ? null : em.find(attribute.getJavaType(), id);
        if (reference == null) {
            bindingResult.rejectValue(getName(), "spring-jpa-admin.validation.constraints.ValidId.message");
            return;
        }
        getWriter().setValue(instance, reference);
    }
}
