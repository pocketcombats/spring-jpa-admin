package com.pocketcombats.admin.util;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.metamodel.PluralAttribute;

import java.lang.reflect.AnnotatedElement;

public class EntityUtils {

    private EntityUtils() {
    }

    public static boolean isInverseSide(EntityManagerFactory emf, PluralAttribute<?, ?, ?> attribute) {
        Boolean inverse = HibernateUtils.isInverse(emf, attribute);
        if (inverse != null) {
            return inverse;
        }

        // The JPA metamodel doesn't expose mappedBy
        return isInverseSideByAnnotations(attribute);
    }

    private static boolean isInverseSideByAnnotations(PluralAttribute<?, ?, ?> attribute) {
        AnnotatedElement member = (AnnotatedElement) attribute.getJavaMember();
        OneToMany oneToMany = member.getAnnotation(OneToMany.class);
        if (oneToMany != null) {
            return !oneToMany.mappedBy().isEmpty();
        } else {
            ManyToMany manyToMany = member.getAnnotation(ManyToMany.class);
            return manyToMany != null && !manyToMany.mappedBy().isEmpty();
        }
    }
}
