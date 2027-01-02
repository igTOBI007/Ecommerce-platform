package com.aadil.ecommerce.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CheckoutRequestTest {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> violatedFields(CheckoutRequest request) {
        return validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void validAddress_hasNoViolations() {
        assertThat(violatedFields(new CheckoutRequest("12 MG Road, Bengaluru 560001"))).isEmpty();
    }

    @Test
    void blankAddress_isRejected() {
        assertThat(violatedFields(new CheckoutRequest("   "))).containsExactly("shippingAddress");
    }

    @Test
    void addressOfExactly500Characters_isAccepted() {
        assertThat(violatedFields(new CheckoutRequest("a".repeat(500)))).isEmpty();
    }

    @Test
    void addressAbove500Characters_isRejected() {
        assertThat(violatedFields(new CheckoutRequest("a".repeat(501)))).containsExactly("shippingAddress");
    }
}