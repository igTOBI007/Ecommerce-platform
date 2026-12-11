package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aadil.ecommerce.dto.RegisterRequest;
import com.aadil.ecommerce.dto.UserResponse;
import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.exception.EmailAlreadyExistsException;
import com.aadil.ecommerce.repository.RoleRepository;
import com.aadil.ecommerce.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    private Role userRole() {
        Role role = new Role();
        role.setName(RoleName.ROLE_USER);
        return role;
    }

    @Test
    void register_savesUserWithHashedPasswordAndUserRole() {
        when(userRepository.existsByEmail("aadil@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_USER)).thenReturn(Optional.of(userRole()));
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        UserResponse response = authService.register(
                new RegisterRequest("Aadil Raza", "aadil@example.com", "password123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertThat(saved.getPassword()).isEqualTo("hashed-password");
        assertThat(saved.getRoles()).extracting(Role::getName).containsExactly(RoleName.ROLE_USER);
        assertThat(response.email()).isEqualTo("aadil@example.com");
        assertThat(response.roles()).containsExactly("ROLE_USER");
    }

    @Test
    void register_trimsAndLowercasesTheEmail() {
        when(userRepository.existsByEmail("aadil@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_USER)).thenReturn(Optional.of(userRole()));
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        UserResponse response = authService.register(
                new RegisterRequest("Aadil Raza", "  Aadil@Example.COM ", "password123"));

        assertThat(response.email()).isEqualTo("aadil@example.com");
    }

    @Test
    void register_throwsAndSavesNothing_whenTheEmailIsTaken() {
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Someone", "taken@example.com", "password123")))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_throws_whenTheUserRoleWasNeverSeeded() {
        when(userRepository.existsByEmail("aadil@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Aadil Raza", "aadil@example.com", "password123")))
                .isInstanceOf(IllegalStateException.class);
    }
}