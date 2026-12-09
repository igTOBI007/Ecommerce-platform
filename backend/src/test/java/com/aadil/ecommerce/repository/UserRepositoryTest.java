package com.aadil.ecommerce.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import com.aadil.ecommerce.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private TestEntityManager entityManager;

    private User newUser(String email) {
        User user = new User();
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPassword("not-a-real-hash");
        return user;
    }

    @Test
    void findByEmail_returnsTheUser_whenItExists() {
        userRepository.save(newUser("aadil@example.com"));

        assertThat(userRepository.findByEmail("aadil@example.com")).isPresent();
    }

    @Test
    void existsByEmail_isTrueOnlyForSavedEmails() {
        userRepository.save(newUser("aadil@example.com"));

        assertThat(userRepository.existsByEmail("aadil@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("nobody@example.com")).isFalse();
    }

    @Test
    void save_rejectsADuplicateEmail() {
        userRepository.saveAndFlush(newUser("same@example.com"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(newUser("same@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_storesTheUsersRolesInTheJoinTable() {
        Role role = new Role();
        role.setName(RoleName.ROLE_USER);
        roleRepository.save(role);

        User user = newUser("roles@example.com");
        user.getRoles().add(role);
        User saved = userRepository.save(user);

        entityManager.flush();
        entityManager.clear();

        User found = userRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getRoles())
                .extracting(Role::getName)
                .containsExactly(RoleName.ROLE_USER);
    }
}