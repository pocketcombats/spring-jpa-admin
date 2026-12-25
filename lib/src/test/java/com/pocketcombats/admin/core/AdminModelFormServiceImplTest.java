package com.pocketcombats.admin.core;

import com.pocketcombats.admin.core.field.AdminFormFieldValueAccessor;
import com.pocketcombats.admin.core.field.DelegatingAdminFormFieldValueAccessorImpl;
import com.pocketcombats.admin.core.field.ToManyFormFieldAccessor;
import com.pocketcombats.admin.core.field.ToOneFormFieldAccessor;
import com.pocketcombats.admin.core.formatter.ToStringValueFormatter;
import com.pocketcombats.admin.core.links.AdminRelationLinkService;
import com.pocketcombats.admin.core.permission.AdminPermissionService;
import com.pocketcombats.admin.core.uniqueness.AdminUniqueConstraint;
import com.pocketcombats.admin.data.form.AdminFormField;
import com.pocketcombats.admin.data.form.EntityDetails;
import com.pocketcombats.admin.history.AdminHistoryWriter;
import com.pocketcombats.admin.history.NoOpAdminHistoryWriter;
import com.pocketcombats.admin.test.JpaTestHarness;
import com.pocketcombats.admin.test.JpaTestUtils;
import com.pocketcombats.admin.test.StubPermissionService;
import com.pocketcombats.admin.test.TestCategory;
import com.pocketcombats.admin.test.TestFields;
import com.pocketcombats.admin.test.TestModels;
import com.pocketcombats.admin.test.TestPost;
import com.pocketcombats.admin.widget.Option;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.PluralAttribute;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.ObjectError;
import org.springframework.validation.SmartValidator;
import org.springframework.validation.ValidationUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import static com.pocketcombats.admin.test.TestForms.formData;
import static com.pocketcombats.admin.test.TestMessages.INVALID_VALUE_CODE;
import static com.pocketcombats.admin.test.TestMessages.UNIQUENESS_VIOLATION_FIELDS_CODE;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Exercises the form service against a real H2-backed {@link EntityManager}: form values are bound
 * through the real field accessors and outcomes are asserted as entity/database state.
 */
class AdminModelFormServiceImplTest {

    @RegisterExtension
    static JpaTestHarness jpa = JpaTestHarness.withDefaultEntities();

    private static final String UNCONVERTIBLE_INSTANT = "2023-06-38T33:00";

    private EntityManager em;

    @BeforeEach
    void setUp() {
        em = jpa.em();
        JpaTestUtils.seedCategories(jpa.emf(), 2);
    }

    @Test
    void updateWithValidationErrorKeepsEditIdentity() throws Exception {
        TestableFormService service = service(categoryModel());

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("category", "1", formData("model-field-name", "")));

        assertTrue(result.bindingResult().hasErrors());
        // A null id would make the re-rendered form post to the create endpoint,
        // inserting a duplicate row on retry
        assertEquals("1", result.entityDetails().id());
        assertTrue(service.rollbackRequested);
    }

    @Test
    void updateAppliesChangesAndKeepsEditIdentity() throws Exception {
        TestableFormService service = service(categoryModel());

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("category", "1", formData("model-field-name", "Renamed")));

        assertFalse(result.bindingResult().hasErrors());
        assertEquals("1", result.entityDetails().id());
        assertFalse(service.rollbackRequested);
        assertEquals("Renamed", categoryName(1L));
    }

    @Test
    void createWithValidationErrorKeepsCreateIdentity() throws Exception {
        TestableFormService service = service(categoryModel());

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.create("category", formData(
                        "model-field-id", "7",
                        "model-field-name", ""
                )));

        assertTrue(result.bindingResult().hasErrors());
        assertNull(result.entityDetails().id());
        assertTrue(service.rollbackRequested);
    }

    @Test
    void createdEntityExposesItsNewId() throws Exception {
        TestableFormService service = service(categoryModel());

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.create("category", formData(
                        "model-field-id", "7",
                        "model-field-name", "Fresh"
                )));

        assertFalse(result.bindingResult().hasErrors());
        assertEquals("7", result.entityDetails().id());
        assertEquals("Fresh", categoryName(7L));
    }

    @ParameterizedTest
    @ValueSource(strings = {"999", "not-a-number"})
    void staleOrMalformedIdIsReportedAsNotFound(String stringId) {
        TestableFormService service = service(categoryModel());

        UnknownModelException e = assertThrows(
                UnknownModelException.class,
                () -> service.details("category", stringId)
        );
        assertTrue(Objects.requireNonNull(e.getMessage()).contains(stringId));
    }

    @Test
    void detailsResolvesExistingEntity() throws Exception {
        TestableFormService service = service(categoryModel());

        EntityDetails details = service.details("category", "2");

        assertEquals("2", details.id());
    }

    @Test
    void errorReRenderReadsFieldsFromTheStillManagedEntity() throws Exception {
        JpaTestUtils.seedPost(jpa.emf(), 1L);
        ManagedStateRecordingAccessor readOnlyAccessor = new ManagedStateRecordingAccessor("category");
        TestableFormService service = service(postModel(
                textField("category", false, readOnlyAccessor),
                postTimeField()
        ));

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("post", "1", formData("model-field-postTime", UNCONVERTIBLE_INSTANT)));

        assertTrue(result.bindingResult().hasErrors());
        assertEquals("1", result.entityDetails().id());
        assertEquals(Boolean.TRUE, readOnlyAccessor.managedOnFirstRead);
    }

    @Test
    void updateWithValidationErrorRendersLazyReadOnlyToManyField() throws Exception {
        JpaTestUtils.seedPost(jpa.emf(), 1L);
        TestableFormService service = service(categoryWithPostsModel());

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("category", "1", formData("model-field-name", "")));

        assertTrue(result.bindingResult().hasErrors());
        assertTrue(service.rollbackRequested);
        assertEquals(
                List.of("1"),
                formField(result.entityDetails(), "posts").value(),
                "the lazy collection must render its actual content"
        );
    }

    @Test
    void partiallyBoundStateRequestsRollbackAndReRendersAppliedValues() throws Exception {
        JpaTestUtils.seedPost(jpa.emf(), 1L);
        TestableFormService service = service(postModel(textField(TestPost.class, "title", true), postTimeField()));

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("post", "1", formData(
                        "model-field-title", "Renamed",
                        "model-field-postTime", UNCONVERTIBLE_INSTANT
                )));

        assertTrue(result.bindingResult().hasErrors());
        assertEquals(
                "Renamed",
                formField(result.entityDetails(), "title").value(),
                "the earlier field is applied before the later one is rejected"
        );
        assertTrue(service.rollbackRequested);
    }

    @Test
    void updateWithUnconvertibleValueYieldsFieldError() throws Exception {
        seedPostWithPostTime(Instant.parse("2023-01-01T10:00:00Z"));
        TestableFormService service = service(postModel(postTimeField()));

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("post", "1", formData("model-field-postTime", UNCONVERTIBLE_INSTANT)));

        assertTrue(result.bindingResult().hasFieldErrors("postTime"));
        assertEquals(
                INVALID_VALUE_CODE,
                Objects.requireNonNull(result.bindingResult().getFieldError("postTime")).getCode()
        );
        assertEquals("1", result.entityDetails().id());
        assertTrue(service.rollbackRequested);
    }

    @Test
    void updateAppliesConvertedTemporalValue() throws Exception {
        seedPostWithPostTime(Instant.parse("2023-01-01T10:00:00Z"));
        TestableFormService service = service(postModel(postTimeField()));

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("post", "1", formData("model-field-postTime", "2023-06-18T11:00:00Z")));

        assertFalse(result.bindingResult().hasErrors());
        assertFalse(service.rollbackRequested);
        assertEquals(Instant.parse("2023-06-18T11:00:00Z"), postTime(1L));
    }

    @Test
    void unknownFieldNameIsReportedAsNotFound() {
        TestableFormService service = service(categoryModel());

        UnknownModelException e = assertThrows(
                UnknownModelException.class,
                () -> service.updateField("category", "1", "nope", "x")
        );
        assertTrue(Objects.requireNonNull(e.getMessage()).contains("nope"));
    }

    @Test
    void singleFieldUpdateEnforcesUniqueConstraints() throws Exception {
        TestableFormService service = service(categoryModel(List.of(new NameUniqueConstraint("Name"))));

        BindingResult result = inServiceTransaction(service, () ->
                service.updateField("category", "1", "name", "Category 2"));

        assertTrue(result.hasErrors());
        assertEquals(
                UNIQUENESS_VIOLATION_FIELDS_CODE,
                result.getGlobalErrors().get(0).getCode()
        );
        assertTrue(service.rollbackRequested);
    }

    @Test
    void singleFieldUpdatePersistsAcceptedValue() throws Exception {
        TestableFormService service = service(categoryModel(List.of(new NameUniqueConstraint("Name"))));

        BindingResult result = inServiceTransaction(service, () ->
                service.updateField("category", "1", "name", "Renamed"));

        assertFalse(result.hasErrors());
        assertEquals("Renamed", categoryName(1L));
    }

    @Test
    void updateKeepingUniqueValueIsNotAConflict() throws Exception {
        TestableFormService service = service(categoryModel(List.of(new NameUniqueConstraint("Name"))));

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("category", "1", formData("model-field-name", "Category 1")));

        assertFalse(result.bindingResult().hasErrors());
        assertEquals("Category 1", categoryName(1L));
    }

    @Test
    void uniquenessViolationMessageArgsArePlainText() throws Exception {
        TestableFormService service = service(categoryModel(List.of(new NameUniqueConstraint("Category <name>"))));

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("category", "1", formData("model-field-name", "Category 2")));

        assertTrue(result.bindingResult().hasErrors());
        ObjectError error = result.bindingResult().getGlobalErrors().get(0);
        assertEquals(UNIQUENESS_VIOLATION_FIELDS_CODE, error.getCode());
        // The message templates are plain text ({1} conflicting id, {2} field labels):
        // args must not be HTML-escaped or markup-wrapped
        assertArrayEquals(new Object[]{"category", "2", "Category <name>"}, error.getArguments());
    }

    @Test
    void uniquenessViolationErrorCarriesConflictCoordinatesForTheViewLink() throws Exception {
        // The message itself is plain text, so navigation to the conflicting entity is carried as
        // structured data on the error and rendered as a real link by the form template.
        TestableFormService service = service(categoryModel(List.of(new NameUniqueConstraint("Name"))));

        AdminModelEditingResult result = inServiceTransaction(service, () ->
                service.update("category", "1", formData("model-field-name", "Category 2")));

        ObjectError error = result.bindingResult().getGlobalErrors().get(0);
        UniquenessViolationError conflict = assertInstanceOf(UniquenessViolationError.class, error);
        assertEquals("category", conflict.getConflictingModel());
        assertEquals("2", conflict.getConflictingEntityId());
    }

    @Test
    void detailsIsDeniedWithoutViewPermission() {
        StubPermissionService permissions = new StubPermissionService();
        permissions.deny("category");

        assertThrows(
                AccessDeniedException.class,
                () -> service(categoryModel(), permissions).details("category", "1")
        );
    }

    // Every source of a read-only edit form
    static Stream<Arguments> readOnlyEditSources() {
        return Stream.of(
                arguments("no edit permission", /* canEdit */ false, /* fieldUpdatable */ true, /* modelUpdatable */ true),
                arguments("field not updatable", true, false, true),
                arguments("model not updatable", true, true, false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("readOnlyEditSources")
    void readOnlyRelationRendersOnlyItsCurrentValue(
            String source,
            boolean canEdit,
            boolean fieldUpdatable,
            boolean modelUpdatable
    ) throws Exception {
        JpaTestUtils.seedPost(jpa.emf(), 2L);
        StubPermissionService permissions = new StubPermissionService();
        if (!canEdit) {
            permissions.denyEdit("post");
        }
        AdminRegisteredModel model = TestModels.model("post", TestPost.class)
                .entityType(jpa.emf().getMetamodel().entity(TestPost.class))
                .updatable(modelUpdatable)
                .fields(categoryField(fieldUpdatable))
                .build();

        AdminFormField category = formField(service(model, permissions).details("post", "1"), "category");

        assertTrue(category.readonly());
        assertEquals(Map.of("_options", List.of(categoryOption(2))), category.templateData());
    }

    @Test
    void fieldReadOnlyOnlyWhenEditingKeepsItsChoicesOnTheCreateForm() throws Exception {
        TestableFormService service = service(postModel(categoryField(false)));

        AdminFormField category = formField(service.create("post"), "category");

        assertFalse(category.readonly());
        assertEquals(
                List.of(Option.EMPTY, categoryOption(1), categoryOption(2)),
                category.templateData().get("_options"),
                "the empty choice and both categories"
        );
    }

    @Test
    void updateIsDeniedWithoutEditPermission() {
        StubPermissionService permissions = new StubPermissionService();
        permissions.denyEdit("category");

        assertThrows(
                AccessDeniedException.class,
                () -> service(categoryModel(), permissions)
                        .update("category", "1", formData("model-field-name", "Renamed"))
        );
    }

    @Test
    void singleFieldUpdateIsDeniedWithoutEditPermission() {
        StubPermissionService permissions = new StubPermissionService();
        permissions.denyEdit("category");

        assertThrows(
                AccessDeniedException.class,
                () -> service(categoryModel(), permissions)
                        .updateField("category", "1", "name", "Renamed")
        );
    }

    @Test
    void createIsDeniedWithoutCreatePermission() {
        StubPermissionService permissions = new StubPermissionService();
        permissions.denyCreate("category");

        assertThrows(
                AccessDeniedException.class,
                () -> service(categoryModel(), permissions)
                        .create("category", formData("model-field-id", "7", "model-field-name", "Fresh"))
        );
    }

    @Test
    void createIsDeniedOnNonInsertableModel() {
        AdminRegisteredModel model = TestModels.model("category", TestCategory.class)
                .entityType(jpa.emf().getMetamodel().entity(TestCategory.class))
                .insertable(false)
                .fields(textField(TestCategory.class, "id", false), textField(TestCategory.class, "name", true))
                .build();

        assertThrows(
                AccessDeniedException.class,
                () -> service(model).create("category", formData("model-field-id", "7", "model-field-name", "Fresh"))
        );
    }

    @Test
    void blankCreateFormIsDeniedWithoutCreatePermission() {
        StubPermissionService permissions = new StubPermissionService();
        permissions.denyCreate("category");

        assertThrows(
                AccessDeniedException.class,
                () -> service(categoryModel(), permissions).create("category")
        );
    }

    private TestableFormService service(AdminRegisteredModel model) {
        return service(model, new StubPermissionService());
    }

    private TestableFormService service(AdminRegisteredModel model, AdminPermissionService permissions) {
        AdminModelRegistryImpl registry = TestModels.registry(model);
        ConversionService conversionService = DefaultConversionService.getSharedInstance();
        return new TestableFormService(
                registry,
                new NoOpAdminHistoryWriter(),
                new AdminRelationLinkService(
                        registry,
                        new AdminModelListEntityMapper(em, conversionService),
                        em,
                        permissions,
                        conversionService
                ),
                em,
                new NotBlankNameValidator(),
                permissions,
                conversionService,
                new StaticMessageSource()
        );
    }

    private AdminRegisteredModel categoryModel() {
        return categoryModel(List.of());
    }

    private AdminRegisteredModel categoryModel(List<AdminUniqueConstraint> uniqueConstraints) {
        return TestModels.model("category", TestCategory.class)
                .label("Category")
                .entityType(jpa.emf().getMetamodel().entity(TestCategory.class))
                .fields(
                        textField(TestCategory.class, "id", false),
                        textField(TestCategory.class, "name", true)
                )
                .uniqueConstraints(uniqueConstraints)
                .build();
    }

    // Category with its inverse-mapped, hence read-only, lazy posts collection
    private AdminRegisteredModel categoryWithPostsModel() {
        ConversionService conversionService = DefaultConversionService.getSharedInstance();
        ToManyFormFieldAccessor postsAccessor = new ToManyFormFieldAccessor(
                em,
                conversionService,
                (PluralAttribute<?, ?, ?>) em.getMetamodel().entity(TestCategory.class).getAttribute("posts"),
                TestFields.reader(TestCategory.class, "posts"),
                TestFields.writer(TestCategory.class, "posts"),
                new EntityOptionMapper(em, conversionService, new ToStringValueFormatter())
        );
        return TestModels.model("category", TestCategory.class)
                .label("Category")
                .entityType(jpa.emf().getMetamodel().entity(TestCategory.class))
                .fields(
                        textField(TestCategory.class, "name", true),
                        new AdminModelField("posts", "posts", null, "admin/widget/multiselect", true, false,
                                postsAccessor)
                )
                .build();
    }

    private AdminRegisteredModel postModel(AdminModelField... fields) {
        return TestModels.model("post", TestPost.class)
                .label("Post")
                .entityType(jpa.emf().getMetamodel().entity(TestPost.class))
                .fields(fields)
                .build();
    }

    private static AdminModelField textField(Class<?> owner, String name, boolean updatable) {
        return textField(name, updatable, new DelegatingAdminFormFieldValueAccessorImpl(
                name,
                new DefaultFormattingConversionService(),
                TestFields.reader(owner, name),
                TestFields.writer(owner, name)
        ));
    }

    private static AdminModelField textField(String name, boolean updatable, AdminFormFieldValueAccessor accessor) {
        return new AdminModelField(name, name, null, "admin/widget/text", true, updatable, accessor);
    }

    private static AdminModelField postTimeField() {
        return textField(TestPost.class, "postTime", true);
    }

    private AdminModelField categoryField(boolean updatable) {
        return new AdminModelField("category", "category", null, "admin/widget/toone", true, updatable,
                categoryAccessor());
    }

    // Uncapped preload: an edited render lists every category
    private ToOneFormFieldAccessor categoryAccessor() {
        return new ToOneFormFieldAccessor(
                em,
                DefaultConversionService.getSharedInstance(),
                em.getMetamodel().entity(TestPost.class).getSingularAttribute("category"),
                true,
                false,
                Integer.MAX_VALUE,
                Integer.MAX_VALUE,
                TestFields.reader(TestPost.class, "category"),
                TestFields.writer(TestPost.class, "category"),
                new EntityOptionMapper(em, DefaultConversionService.getSharedInstance(), new ToStringValueFormatter()),
                null
        );
    }

    private static Option categoryOption(long id) {
        return new Option("id" + id, "Category " + id);
    }

    private static AdminFormField formField(EntityDetails details, String name) {
        return details.fieldGroups().get(0).fields().stream()
                .filter(field -> field.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Runs a service call in its own transaction, completing it the way Spring would:
     * rollback when the service requested it, commit otherwise.
     */
    private <T> T inServiceTransaction(TestableFormService service, Callable<T> call) throws Exception {
        em.getTransaction().begin();
        try {
            T result = call.call();
            if (service.rollbackRequested) {
                em.getTransaction().rollback();
            } else {
                em.getTransaction().commit();
            }
            return result;
        } finally {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        }
    }

    private @Nullable String categoryName(long id) {
        try (EntityManager reader = jpa.emf().createEntityManager()) {
            TestCategory category = reader.find(TestCategory.class, id);
            return category == null ? null : category.getName();
        }
    }

    private void seedPostWithPostTime(Instant postTime) {
        JpaTestUtils.inTransaction(jpa.emf(), seeder -> {
            TestPost post = new TestPost(1L, seeder.find(TestCategory.class, 1L));
            post.setPostTime(postTime);
            seeder.persist(post);
        });
    }

    private @Nullable Instant postTime(long id) {
        try (EntityManager reader = jpa.emf().createEntityManager()) {
            TestPost post = reader.find(TestPost.class, id);
            return post == null ? null : post.getPostTime();
        }
    }

    // Captures the rollback decision instead of requiring Spring transaction infrastructure.
    private static final class TestableFormService extends AdminModelFormServiceImpl {

        boolean rollbackRequested;

        TestableFormService(
                AdminModelRegistry modelRegistry,
                AdminHistoryWriter historyWriter,
                AdminRelationLinkService relationLinkService,
                EntityManager em,
                SmartValidator validator,
                AdminPermissionService permissionService,
                ConversionService conversionService,
                StaticMessageSource messageSource
        ) {
            super(modelRegistry, historyWriter, relationLinkService, em, validator,
                    permissionService, conversionService, messageSource);
        }

        @Override
        protected void setRollbackOnly() {
            rollbackRequested = true;
        }
    }

    // Records whether its first read happened while the entity was still managed.
    private final class ManagedStateRecordingAccessor implements AdminFormFieldValueAccessor {

        private final String name;

        @Nullable Boolean managedOnFirstRead;

        ManagedStateRecordingAccessor(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getDefaultTemplate() {
            return "admin/widget/text";
        }

        @Override
        public Class<?> getReaderJavaType() {
            return String.class;
        }

        @Override
        public Class<?> getWriterJavaType() {
            return Void.TYPE;
        }

        @Override
        public boolean isWritable() {
            return false;
        }

        @Override
        public @Nullable Object readValue(Object instance) {
            if (managedOnFirstRead == null) {
                managedOnFirstRead = em.contains(instance);
            }
            return "read";
        }

        @Override
        public Map<String, Object> getModelAttributes(Object instance, boolean readonly) {
            return Map.of();
        }
    }

    private static final class NameUniqueConstraint implements AdminUniqueConstraint {

        private final String label;

        NameUniqueConstraint(String label) {
            this.label = label;
        }

        @Override
        public Predicate createPredicate(CriteriaBuilder cb, Root<?> root, Object entity) {
            return cb.equal(root.get("name"), ((TestCategory) entity).getName());
        }

        @Override
        public boolean matches(Object entityA, Object entityB) {
            return Objects.equals(((TestCategory) entityA).getName(), ((TestCategory) entityB).getName());
        }

        @Override
        public List<String> getFieldLabels() {
            return List.of(label);
        }
    }

    private static final class NotBlankNameValidator implements SmartValidator {

        @Override
        public boolean supports(Class<?> clazz) {
            return true;
        }

        @Override
        public void validate(Object target, Errors errors) {
            if (target instanceof TestCategory) {
                ValidationUtils.rejectIfEmptyOrWhitespace(errors, "name", "test.blank");
            }
        }

        @Override
        public void validate(Object target, Errors errors, Object... validationHints) {
            validate(target, errors);
        }
    }
}
