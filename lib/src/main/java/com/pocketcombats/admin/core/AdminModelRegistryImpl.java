package com.pocketcombats.admin.core;

import com.pocketcombats.admin.util.ModelNameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public class AdminModelRegistryImpl implements AdminModelRegistry {

    private static final Logger LOG = LoggerFactory.getLogger(AdminModelRegistryImpl.class);

    private final Map<String, List<AdminRegisteredModel>> categorizedModels;
    private final Map<String, AdminRegisteredModel> modelsByName;
    private final Map<Class<?>, List<AdminRegisteredModel>> modelsByEntityClass;

    public AdminModelRegistryImpl(
            // Category -> [Model]
            Map<String, List<AdminRegisteredModel>> models
    ) {
        this.categorizedModels = models;
        List<AdminRegisteredModel> allModels = models.values().stream().flatMap(List::stream).toList();
        this.modelsByName = allModels.stream()
                .collect(Collectors.toMap(
                        AdminRegisteredModel::modelName,
                        Function.identity(),
                        (first, second) -> {
                            throw new IllegalStateException("Duplicate admin model name: " + first.modelName());
                        }
                ));
        this.modelsByEntityClass = allModels.stream()
                .collect(Collectors.groupingBy(model -> model.entityDetails().entityClass()));
        modelsByEntityClass.replaceAll((entityClass, registrations) ->
                registrations.stream()
                        .sorted(Comparator.comparing(AdminRegisteredModel::modelName, ModelNameUtils.primaryFirst(entityClass)))
                        .toList()
        );
        modelsByEntityClass.forEach((entityClass, registrations) -> {
            if (registrations.size() > 1) {
                LOG.warn(
                        "Entity {} is registered as admin models {}; lookups by entity class resolve to the first one",
                        entityClass.getName(),
                        registrations.stream().map(AdminRegisteredModel::modelName).toList()
                );
            }
        });
    }

    @Override
    public Map<String, List<AdminRegisteredModel>> getCategorizedModels() {
        return categorizedModels;
    }

    @Override
    public AdminRegisteredModel resolve(String modelName) throws UnknownModelException {
        AdminRegisteredModel model = modelsByName.get(modelName);
        if (model == null) {
            throw new UnknownModelException();
        }
        return model;
    }

    @Override
    public Optional<AdminRegisteredModel> findByEntityClass(Class<?> entityClass) {
        List<AdminRegisteredModel> registrations = modelsByEntityClass.get(entityClass);
        return registrations == null ? Optional.empty() : Optional.of(registrations.get(0));
    }

    @Override
    public List<AdminRegisteredModel> findAllByEntityClass(Class<?> entityClass) {
        return modelsByEntityClass.getOrDefault(entityClass, List.of());
    }
}
