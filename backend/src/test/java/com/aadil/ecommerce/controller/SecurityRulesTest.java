package com.aadil.ecommerce.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.repository.RoleRepository;
import com.aadil.ecommerce.repository.UserRepository;
import com.aadil.ecommerce.service.TokenService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityRulesTest {

    private static final String ME_URL = "/api/users/me";
    private static final String ADMIN_URL = "/api/admin/ping";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private JwtEncoder jwtEncoder;

    private Role userRole;
    private Role adminRole;

    @BeforeEach
    void createRoles() {
        userRole = savedRole(RoleName.ROLE_USER);
        adminRole = savedRole(RoleName.ROLE_ADMIN);
    }

    private Role savedRole(RoleName roleName) {
        Role role = new Role();
        role.setName(roleName);
        return roleRepository.save(role);
    }

    private User savedUser(String email, Role... roles) {
        User user = new User();
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPassword("not-a-real-hash");
        for (Role role : roles) {
            user.getRoles().add(role);
        }
        return userRepository.save(user);
    }

    private String bearerFor(User user) {
        return "Bearer " + tokenService.generateToken(user);
    }

    private String expiredBearerFor(String email) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(email)
                .issuedAt(now.minus(2, ChronoUnit.HOURS))
                .expiresAt(now.minus(1, ChronoUnit.HOURS))
                .claim("roles", List.of("ROLE_USER"))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    @Test
    void health_isPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void me_returns401_withoutAToken() throws Exception {
        mockMvc.perform(get(ME_URL))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_returns401_withAMalformedToken() throws Exception {
        mockMvc.perform(get(ME_URL).header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_returns401_withAnExpiredToken() throws Exception {
        savedUser("expired@example.com", userRole);

        mockMvc.perform(get(ME_URL)
                        .header(HttpHeaders.AUTHORIZATION, expiredBearerFor("expired@example.com")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_returnsTheLoggedInUser_withAValidToken() throws Exception {
        User user = savedUser("member@example.com", userRole);

        mockMvc.perform(get(ME_URL).header(HttpHeaders.AUTHORIZATION, bearerFor(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("member@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_USER"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void adminPing_returns401_withoutAToken() throws Exception {
        mockMvc.perform(get(ADMIN_URL))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminPing_returns403_forARegularUser() throws Exception {
        User user = savedUser("regular@example.com", userRole);

        mockMvc.perform(get(ADMIN_URL).header(HttpHeaders.AUTHORIZATION, bearerFor(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPing_returns200_forAnAdmin() throws Exception {
        User admin = savedUser("boss@example.com", userRole, adminRole);

        mockMvc.perform(get(ADMIN_URL).header(HttpHeaders.AUTHORIZATION, bearerFor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Admin access confirmed"));
    }
}