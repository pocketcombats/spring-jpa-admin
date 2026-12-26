package com.pocketcombats.admin.core;

import com.pocketcombats.admin.test.JpaTestHarness;
import com.pocketcombats.admin.test.JpaTestUtils;
import com.pocketcombats.admin.test.TestCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.convert.support.DefaultConversionService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EntityIdConverterTest {

    @RegisterExtension
    static JpaTestHarness jpa = JpaTestHarness.withDefaultEntities();

    private EntityIdConverter converter;

    @BeforeEach
    void setUp() {
        converter = new EntityIdConverter(jpa.em(), new DefaultConversionService());
    }

    @Test
    void stringIdIsTheConvertedIdentifier() {
        JpaTestUtils.seedCategories(jpa.emf(), 1);
        TestCategory category = jpa.em().find(TestCategory.class, 1L);

        assertEquals("1", converter.stringId(category));
    }

    @Test
    void parseIdConvertsToTheIdType() {
        assertEquals(7L, converter.parseId(Long.class, "7"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"seven", "", "6.7"})
    void malformedIdsAreNullInsteadOfFailing(String stringId) {
        assertNull(converter.parseId(Long.class, stringId));
    }
}
