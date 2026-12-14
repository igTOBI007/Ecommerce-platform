package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService userDetailsService;

    private User storedUser(boolean enabled) {
        Role role = new Role();
        role.setName(RoleName.ROLE_ADMIN);

        User user = new User();
        user.setEmail("aadil@example.com");
        user.setPassword("hashed-password");
        user.setEnabled(enabled);
        user.getRoles().add(role);
        return user;
    }

    @Test
    void loadUserByUsername_returnsTheHashAndTheRoleAuthorities() {
        when(userRepository.findByEmail("aadil@example.com"))
                .thenReturn(Optional.of(storedUser(true)));

        UserDetails details = userDetailsService.loadUserByUsername("aadil@example.com");

        List<String> authorities = details.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertThat(details.getUsername()).isEqualTo("aadil@example.com");
        assertThat(details.getPassword()).isEqualTo("hashed-password");
        assertThat(authorities).containsExactly("ROLE_ADMIN");
        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void loadUserByUsername_trimsAndLowercasesTheEmail() {
        when(userRepository.findByEmail("aadil@example.com"))
                .thenReturn(Optional.of(storedUser(true)));

        UserDetails details = userDetailsService.loadUserByUsername("  Aadil@Example.COM ");

        assertThat(details.getUsername()).isEqualTo("aadil@example.com");
    }

    @Test
    void loadUserByUsername_throws_whenTheUserDoesNotExist() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("nobody@example.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void loadUserByUsername_marksADisabledAccountAsDisabled() {
        when(userRepository.findByEmail("aadil@example.com"))
                .thenReturn(Optional.of(storedUser(false)));

        UserDetails details = userDetailsService.loadUserByUsername("aadil@example.com");

        assertThat(details.isEnabled()).isFalse();
    }
}