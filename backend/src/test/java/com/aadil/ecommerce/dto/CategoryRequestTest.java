package com.aadil.ecommerce.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CategoryRequestTest {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> violatedFields(CategoryRequest request) {
        Set<ConstraintViolation<CategoryRequest>> violations = validator.validate(request);
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void validRequest_hasNoViolations() {
        CategoryRequest request = new CategoryRequest("Electronics", "Phones and laptops");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void missingDescription_isAllowed() {
        CategoryRequest request = new CategoryRequest("Electronics", null);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void blankName_isRejected() {
        CategoryRequest request = new CategoryRequest("   ", "Phones and laptops");

        assertThat(violatedFields(request)).containsExactly("name");
    }

    @Test
    void tooLongName_isRejected() {
        CategoryRequest request = new CategoryRequest("a".repeat(101), null);

        assertThat(violatedFields(request)).containsExactly("name");
    }

    @Test
    void tooLongDescription_isRejected() {
        CategoryRequest request = new CategoryRequest("Electronics", "a".repeat(501));

        assertThat(violatedFields(request)).containsExactly("description");
    }
}