package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.LoginRequest;
import com.bolsauda.backend.dto.request.RegisterRequest;
import com.bolsauda.backend.dto.response.AuthResponse;
import com.bolsauda.backend.dto.response.UserResponse;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.security.JwtService;
import com.bolsauda.backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock private UserService userService;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private JwtService jwtService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService("bolsauda-test-secret-key-at-least-32-bytes", 86_400_000L);
        authService = new AuthServiceImpl(userService, userRepository, passwordEncoder, jwtService);
    }

    @Test
    void registersUserAndReturnsJwt() {
        UUID userId = UUID.randomUUID();
        UserResponse created = new UserResponse(
                userId, "Ramesh Patel", "ramesh@bolsauda.in", "9876543210", true,
                LocalDateTime.now(), LocalDateTime.now());
        when(userService.createUser(any())).thenReturn(created);

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Ramesh Patel");
        request.setEmail("ramesh@bolsauda.in");
        request.setPhoneNumber("9876543210");
        request.setPassword("secret123");

        AuthResponse response = authService.register(request);

        assertThat(response.getUserId()).isEqualTo(userId);
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(86_400L);
        assertThat(jwtService.isTokenValid(response.getAccessToken())).isTrue();
    }

    @Test
    void storesHashedPasswordOnRegistration() {
        PasswordEncoder realEncoder = new BCryptPasswordEncoder();
        UserServiceImpl realUserService = new UserServiceImpl(userRepository, realEncoder);
        AuthServiceImpl realAuthService = new AuthServiceImpl(realUserService, userRepository, realEncoder, jwtService);

        when(userRepository.existsByEmail("ramesh@bolsauda.in")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Ramesh Patel");
        request.setEmail("ramesh@bolsauda.in");
        request.setPassword("secret123");

        realAuthService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        org.mockito.Mockito.verify(userRepository).save(userCaptor.capture());
        String savedPassword = userCaptor.getValue().getPassword();
        assertThat(savedPassword).isNotEqualTo("secret123");
        assertThat(realEncoder.matches("secret123", savedPassword)).isTrue();
    }

    @Test
    void propagatesDuplicateEmailOnRegistration() {
        when(userService.createUser(any())).thenThrow(new DuplicateResourceException("Duplicate email"));

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Ramesh Patel");
        request.setEmail("ramesh@bolsauda.in");
        request.setPassword("secret123");

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void logsInActiveUserAndReturnsJwt() {
        UUID userId = UUID.randomUUID();
        User user = activeUser(userId, "ramesh@bolsauda.in", "hashed", true);
        when(userRepository.findByEmail("ramesh@bolsauda.in")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "hashed")).thenReturn(true);

        LoginRequest request = new LoginRequest();
        request.setEmail("Ramesh@BolSauda.in");
        request.setPassword("secret123");

        AuthResponse response = authService.login(request);

        assertThat(response.getUserId()).isEqualTo(userId);
        assertThat(jwtService.extractUserId(response.getAccessToken())).isEqualTo(userId);
        assertThat(jwtService.extractEmail(response.getAccessToken())).isEqualTo("ramesh@bolsauda.in");
    }

    @Test
    void rejectsLoginWithWrongPassword() {
        User user = activeUser(UUID.randomUUID(), "ramesh@bolsauda.in", "hashed", true);
        when(userRepository.findByEmail("ramesh@bolsauda.in")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        LoginRequest request = new LoginRequest();
        request.setEmail("ramesh@bolsauda.in");
        request.setPassword("wrong");

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void rejectsInactiveUserOnLogin() {
        User user = activeUser(UUID.randomUUID(), "ramesh@bolsauda.in", "hashed", false);
        when(userRepository.findByEmail("ramesh@bolsauda.in")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "hashed")).thenReturn(true);

        LoginRequest request = new LoginRequest();
        request.setEmail("ramesh@bolsauda.in");
        request.setPassword("secret123");

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(DisabledException.class);
    }

    private User activeUser(UUID id, String email, String hashedPassword, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Ramesh Patel");
        user.setEmail(email);
        user.setPassword(hashedPassword);
        user.setActive(active);
        return user;
    }
}
