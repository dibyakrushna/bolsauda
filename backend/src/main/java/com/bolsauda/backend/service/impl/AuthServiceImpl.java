package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.LoginRequest;
import com.bolsauda.backend.dto.request.RegisterRequest;
import com.bolsauda.backend.dto.request.UserCreateRequest;
import com.bolsauda.backend.dto.response.AuthResponse;
import com.bolsauda.backend.dto.response.UserResponse;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.security.JwtService;
import com.bolsauda.backend.service.AuthService;
import com.bolsauda.backend.service.UserService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserService userService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(
            UserService userService,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        UserCreateRequest userCreateRequest = new UserCreateRequest(
                request.getFullName(),
                request.getEmail(),
                request.getPhoneNumber(),
                request.getPassword());
        UserResponse createdUser = userService.createUser(userCreateRequest);
        return buildAuthResponse(createdUser.getId(), createdUser.getFullName(), createdUser.getEmail());
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new DisabledException("User account is inactive");
        }

        return buildAuthResponse(user.getId(), user.getFullName(), user.getEmail());
    }

    private AuthResponse buildAuthResponse(UUID userId, String fullName, String email) {
        String token = jwtService.generateToken(userId, email);
        long expiresInSeconds = jwtService.getExpirationMs() / 1000L;
        return new AuthResponse(token, TOKEN_TYPE, expiresInSeconds, userId, fullName, email);
    }
}
