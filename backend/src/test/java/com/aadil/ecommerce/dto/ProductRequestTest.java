package com.aadil.ecommerce.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProductRequestTest {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> violatedFields(ProductRequest request) {
        Set<ConstraintViolation<ProductRequest>> violations = validator.validate(request);
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void validRequest_hasNoViolations() {
        ProductRequest request = new ProductRequest(
                "Pixel", "A phone", new BigDecimal("799.00"), 10, null, 1L);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void blankName_isRejected() {
        ProductRequest request = new ProductRequest(
                "   ", null, new BigDecimal("799.00"), 10, null, 1L);

        assertThat(violatedFields(request)).containsExactly("name");
    }

    @Test
    void tooLongName_isRejected() {
        ProductRequest request = new ProductRequest(
                "a".repeat(201), null, new BigDecimal("799.00"), 10, null, 1L);

        assertThat(violatedFields(request)).containsExactly("name");
    }

    @Test
    void missingPrice_isRejected() {
        ProductRequest request = new ProductRequest("Pixel", null, null, 10, null, 1L);

        assertThat(violatedFields(request)).containsExactly("price");
    }

    @Test
    void zeroPrice_isRejected() {
        ProductRequest request = new ProductRequest(
                "Pixel", null, new BigDecimal("0.00"), 10, null, 1L);

        assertThat(violatedFields(request)).containsExactly("price");
    }

    @Test
    void moreThanTwoDecimalPlaces_isRejected() {
        ProductRequest request = new ProductRequest(
                "Pixel", null, new BigDecimal("9.999"), 10, null, 1L);

        assertThat(violatedFields(request)).containsExactly("price");
    }

    @Test
    void negativeStock_isRejected() {
        ProductRequest request = new ProductRequest(
                "Pixel", null, new BigDecimal("799.00"), -1, null, 1L);

        assertThat(violatedFields(request)).containsExactly("stockQuantity");
    }

    @Test
    void missingCategory_isRejected() {
        ProductRequest request = new ProductRequest(
                "Pixel", null, new BigDecimal("799.00"), 10, null, null);

        assertThat(violatedFields(request)).containsExactly("categoryId");
    }
}