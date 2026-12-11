package com.aadil.ecommerce.dto;

import java.time.Instant;
import java.util.Set;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        Set<String> roles,
        Instant createdAt) {
}