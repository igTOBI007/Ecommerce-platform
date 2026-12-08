package com.aadil.ecommerce.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class RoleRepositoryTest {

    @Autowired
    private RoleRepository roleRepository;

    private Role newRole(RoleName name) {
        Role role = new Role();
        role.setName(name);
        return role;
    }

    @Test
    void findByName_returnsTheRole_whenItExists() {
        roleRepository.save(newRole(RoleName.ROLE_ADMIN));

        assertThat(roleRepository.findByName(RoleName.ROLE_ADMIN)).isPresent();
    }

    @Test
    void findByName_returnsEmpty_whenTheRoleWasNeverSaved() {
        assertThat(roleRepository.findByName(RoleName.ROLE_USER)).isEmpty();
    }

    @Test
    void save_rejectsADuplicateRoleName() {
        roleRepository.saveAndFlush(newRole(RoleName.ROLE_USER));

        assertThatThrownBy(() -> roleRepository.saveAndFlush(newRole(RoleName.ROLE_USER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}