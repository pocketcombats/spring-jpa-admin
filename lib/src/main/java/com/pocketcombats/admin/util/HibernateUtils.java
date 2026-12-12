package com.pocketcombats.admin.util;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.metamodel.PluralAttribute;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.metamodel.model.domain.PersistentAttribute;
import org.hibernate.persister.collection.CollectionPersister;
import org.jspecify.annotations.Nullable;
import org.springframework.util.ClassUtils;

final class HibernateUtils {

    private static final boolean HIBERNATE_PRESENT = ClassUtils.isPresent(
            "org.hibernate.engine.spi.SessionFactoryImplementor", HibernateUtils.class.getClassLoader()
    );

    private HibernateUtils() {
    }

    /**
     * Whether Hibernate maps the attribute as the inverse side of its relation, or {@code null} when it can't
     * tell: the factory isn't Hibernate's, or the attribute's role is unresolvable (e.g., declared on a
     * {@link jakarta.persistence.MappedSuperclass @MappedSuperclass}).
     */
    static @Nullable Boolean isInverse(EntityManagerFactory emf, PluralAttribute<?, ?, ?> attribute) {
        if (!HIBERNATE_PRESENT) {
            return null;
        }
        if (!(attribute instanceof PersistentAttribute<?, ?> persistentAttribute)) {
            return null;
        }

        SessionFactoryImplementor sessionFactory;
        try {
            sessionFactory = emf.unwrap(SessionFactoryImplementor.class);
        } catch (PersistenceException e) {
            return null;
        }
        CollectionPersister persister = sessionFactory.getMappingMetamodel().findCollectionDescriptor(
                persistentAttribute.getDeclaringType().getTypeName() + "." + persistentAttribute.getName()
        );
        if (persister == null) {
            return null;
        }
        return persister.isInverse();
    }
}
