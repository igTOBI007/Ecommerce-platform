package com.aadil.ecommerce.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CartRequestsTest {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private <T> Set<String> violatedFields(T request) {
        return validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void addRequest_valid_hasNoViolations() {
        assertThat(validator.validate(new AddCartItemRequest(1L, 2))).isEmpty();
    }

    @Test
    void addRequest_missingProduct_isRejected() {
        assertThat(violatedFields(new AddCartItemRequest(null, 2))).containsExactly("productId");
    }

    @Test
    void addRequest_zeroQuantity_isRejected() {
        assertThat(violatedFields(new AddCartItemRequest(1L, 0))).containsExactly("quantity");
    }

    @Test
    void addRequest_quantityAboveTheLimit_isRejected() {
        assertThat(violatedFields(new AddCartItemRequest(1L, 101))).containsExactly("quantity");
    }

    @Test
    void updateRequest_valid_hasNoViolations() {
        assertThat(validator.validate(new UpdateCartItemRequest(5))).isEmpty();
    }

    @Test
    void updateRequest_zeroQuantity_isRejected() {
        assertThat(violatedFields(new UpdateCartItemRequest(0))).containsExactly("quantity");
    }
}