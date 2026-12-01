package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.UserCreateRequest;
import com.bolsauda.backend.dto.request.UserUpdateRequest;
import com.bolsauda.backend.dto.response.UserResponse;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        userService = new UserServiceImpl(userRepository, passwordEncoder);
    }

    @Test
    void createsUserWithHashedPassword() {
        UUID id = UUID.randomUUID();
        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> persisted(invocation.getArgument(0), id));

        UserResponse response = userService.createUser(new UserCreateRequest("  Test User  ", "USER@example.com", "9876543210", "password123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User savedUser = captor.getValue();
        assertThat(response.getId()).isEqualTo(id);
        assertThat(response.getEmail()).isEqualTo("user@example.com");
        assertThat(savedUser.getPassword()).isNotEqualTo("password123");
        assertThat(passwordEncoder.matches("password123", savedUser.getPassword())).isTrue();
    }

    @Test
    void rejectsDuplicateEmail() {
        when(userRepository.existsByEmail("user@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(new UserCreateRequest("Test User", "user@example.com", null, "password123")))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("A user with this email already exists");
    }

    @Test
    void throwsNotFoundWhenUserDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found: " + id);
    }

    @Test
    void updatesUser() {
        UUID id = UUID.randomUUID();
        User user = user(id, "Old Name", "old@example.com", "old number", true);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        UserResponse response = userService.updateUser(id, new UserUpdateRequest("New Name", "1234567890"));

        assertThat(response.getFullName()).isEqualTo("New Name");
        assertThat(response.getPhoneNumber()).isEqualTo("1234567890");
        verify(userRepository).save(user);
    }

    @Test
    void deactivatesUserInsteadOfDeletingIt() {
        UUID id = UUID.randomUUID();
        User user = user(id, "Test User", "user@example.com", null, true);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        UserResponse response = userService.deactivateUser(id);

        assertThat(response.getActive()).isFalse();
        verify(userRepository).save(user);
    }

    private User persisted(User user, UUID id) {
        user.setId(id);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }

    private User user(UUID id, String fullName, String email, String phoneNumber, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhoneNumber(phoneNumber);
        user.setPassword("hashed-password");
        user.setActive(active);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }
}
