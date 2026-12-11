package com.aadil.ecommerce.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RegisterRequestTest {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<String> violatedFields(RegisterRequest request) {
        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void validRequest_hasNoViolations() {
        RegisterRequest request =
                new RegisterRequest("Aadil Raza", "aadil@example.com", "password123");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void blankFields_areRejected() {
        RegisterRequest request = new RegisterRequest("", "", "");

        assertThat(violatedFields(request)).containsExactlyInAnyOrder("fullName", "email", "password");
    }

    @Test
    void malformedEmail_isRejected() {
        RegisterRequest request =
                new RegisterRequest("Aadil Raza", "not-an-email", "password123");

        assertThat(violatedFields(request)).containsExactly("email");
    }

    @Test
    void shortPassword_isRejected() {
        RegisterRequest request = new RegisterRequest("Aadil Raza", "aadil@example.com", "short");

        assertThat(violatedFields(request)).containsExactly("password");
    }
}