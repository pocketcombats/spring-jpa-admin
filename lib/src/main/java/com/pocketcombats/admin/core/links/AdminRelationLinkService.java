package com.pocketcombats.admin.core.links;

import com.pocketcombats.admin.core.AdminModelListEntityMapper;
import com.pocketcombats.admin.core.AdminModelRegistry;
import com.pocketcombats.admin.core.AdminRegisteredModel;
import com.pocketcombats.admin.core.EntityIdConverter;
import com.pocketcombats.admin.core.UnknownModelException;
import com.pocketcombats.admin.core.formatter.SpelExpressionFormatter;
import com.pocketcombats.admin.core.permission.AdminPermissionService;
import com.pocketcombats.admin.data.form.AdminRelationLink;
import com.pocketcombats.admin.data.form.AdminRelationPreview;
import com.pocketcombats.admin.data.list.EntityRelation;
import com.pocketcombats.admin.data.list.Parent;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class AdminRelationLinkService {

    private static final Logger LOG = LoggerFactory.getLogger(AdminRelationLinkService.class);

    private final AdminModelRegistry modelRegistry;
    private final AdminModelListEntityMapper mapper;
    private final EntityManager em;
    private final AdminPermissionService permissionService;
    private final EntityIdConverter idConverter;

    public AdminRelationLinkService(
            AdminModelRegistry modelRegistry,
            AdminModelListEntityMapper mapper,
            EntityManager em,
            AdminPermissionService permissionService,
            EntityIdConverter idConverter
    ) {
        this.modelRegistry = modelRegistry;
        this.mapper = mapper;
        this.em = em;
        this.permissionService = permissionService;
        this.idConverter = idConverter;
    }

    public List<AdminRelationLink> collectRelationLinks(AdminRegisteredModel model, Object entity) {
        return model.links().stream()
                .map(adminModelLink -> createRelationLink(entity, adminModelLink))
                .filter(Objects::nonNull)
                .toList();
    }

    private @Nullable AdminRelationLink createRelationLink(Object entity, AdminModelLink modelLink) {
        AdminRegisteredModel targetModel = modelRegistry.findByEntityClass(modelLink.target()).orElse(null);
        if (targetModel == null) {
            // AdminModelRegistryBuilder warns about this when it builds the registry, so not per render
            LOG.debug("Skipping link to {}: it isn't a registered admin model", modelLink.target().getName());
            return null;
        }
        if (!permissionService.canView(targetModel)) {
            return null;
        }
        String label = modelLink.label();
        if (StringUtils.isEmpty(label)) {
            label = targetModel.label();
        }
        return new AdminRelationLink(
                label,
                targetModel.modelName(),
                createRelationPreviews(targetModel, modelLink, entity)
        );
    }

    private List<AdminRelationPreview> createRelationPreviews(
            AdminRegisteredModel model,
            AdminModelLink modelLink,
            Object ref
    ) {
        if (modelLink.preview() < 1) {
            return Collections.emptyList();
        }

        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<?> query = cb.createQuery(modelLink.target());
        Root<?> root = query.from(modelLink.target());
        Predicate predicate = modelLink.predicateFactory().createPredicate(ref, root);
        query.where(predicate);
        LinkOrderFactory orderFactory = modelLink.orderFactory();
        if (orderFactory != null) {
            query.orderBy(orderFactory.create(root));
        }
        List<?> resultList = em.createQuery(query)
                .setMaxResults(modelLink.preview())
                .getResultList();
        return resultList.stream()
                .map(entity -> createPreview(model, entity, modelLink.formatter()))
                .toList();
    }

    private AdminRelationPreview createPreview(
            AdminRegisteredModel model,
            Object entity,
            @Nullable SpelExpressionFormatter formatter
    ) {
        String representation = formatter != null
                ? formatter.format(entity, linkVariables(model))
                : Objects.toString(mapper.entityRepresentation(model, entity), null);
        return new AdminRelationPreview(idConverter.stringId(entity), representation);
    }

    private static Map<String, ?> linkVariables(AdminRegisteredModel target) {
        Object adminModel = target.adminModel();
        return adminModel == null
                ? Collections.emptyMap()
                : Map.of(AdminModelLink.MODEL_VARIABLE, adminModel);
    }

    @Transactional(readOnly = true)
    public Parent getParentInfo(EntityRelation relation) throws UnknownModelException {
        AdminRegisteredModel model = modelRegistry.resolve(relation.model());
        if (!permissionService.canView(model)) {
            throw new AccessDeniedException("You don't have permission to view " + relation.model());
        }
        Object id = idConverter.parseId(model.entityDetails().idAttribute().getJavaType(), relation.id());
        Object entity = id == null ? null : em.find(model.entityDetails().entityClass(), id);
        if (entity == null) {
            throw new UnknownModelException(
                    "Entity " + relation.id() + " of model " + relation.model() + " does not exist"
            );
        }
        AdminRelationPreview preview = createPreview(model, entity, null);
        return new Parent(model.label(), model.modelName(), preview);
    }
}
