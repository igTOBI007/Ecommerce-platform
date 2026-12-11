package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aadil.ecommerce.config.JwtConfig;
import com.aadil.ecommerce.config.JwtProperties;
import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import com.aadil.ecommerce.entity.User;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;

class TokenServiceTest {

    private static final String SECRET = "test-only-secret-that-is-at-least-32-characters-long";
    private static final String OTHER_SECRET = "a-completely-different-secret-with-32-chars";

    private final JwtConfig config = new JwtConfig();
    private SecretKey key;
    private JwtDecoder jwtDecoder;
    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties(SECRET, 60);
        key = config.jwtSecretKey(properties);
        jwtDecoder = config.jwtDecoder(key);
        tokenService = new TokenService(config.jwtEncoder(key), properties);
    }

    private TokenService tokenServiceWith(String secret) {
        JwtProperties properties = new JwtProperties(secret, 60);
        SecretKey otherKey = config.jwtSecretKey(properties);
        return new TokenService(config.jwtEncoder(otherKey), properties);
    }

    private User userWithRole(RoleName roleName) {
        Role role = new Role();
        role.setName(roleName);

        User user = new User();
        user.setEmail("aadil@example.com");
        user.getRoles().add(role);
        return user;
    }

    @Test
    void generateToken_containsTheSubjectAndTheRoles() {
        String token = tokenService.generateToken(userWithRole(RoleName.ROLE_USER));

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getSubject()).isEqualTo("aadil@example.com");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ROLE_USER");
    }

    @Test
    void generateToken_expiresAfterTheConfiguredLifetime() {
        String token = tokenService.generateToken(userWithRole(RoleName.ROLE_USER));

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()))
                .isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    void decoder_rejectsATokenSignedWithAnotherSecret() {
        String forged = tokenServiceWith(OTHER_SECRET)
                .generateToken(userWithRole(RoleName.ROLE_ADMIN));

        assertThatThrownBy(() -> jwtDecoder.decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void decoder_rejectsAnExpiredToken() {
        JwtEncoder encoder = config.jwtEncoder(key);
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("aadil@example.com")
                .issuedAt(now.minus(2, ChronoUnit.HOURS))
                .expiresAt(now.minus(1, ChronoUnit.HOURS))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String expired = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        assertThatThrownBy(() -> jwtDecoder.decode(expired)).isInstanceOf(JwtException.class);
    }
}