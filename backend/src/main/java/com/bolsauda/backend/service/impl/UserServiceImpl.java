package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.UserCreateRequest;
import com.bolsauda.backend.dto.request.UserUpdateRequest;
import com.bolsauda.backend.dto.response.UserResponse;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public UserResponse createUser(UserCreateRequest request) {
        String email = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("A user with this email already exists");
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhoneNumber(normalizeOptional(request.getPhoneNumber()));
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setActive(true);

        return toResponse(userRepository.save(user));
    }

    @Override
    public UserResponse getUserById(UUID id) {
        return toResponse(findUser(id));
    }

    @Override
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public UserResponse updateUser(UUID id, UserUpdateRequest request) {
        User user = findUser(id);
        user.setFullName(request.getFullName().trim());
        user.setPhoneNumber(normalizeOptional(request.getPhoneNumber()));
        return toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserResponse deactivateUser(UUID id) {
        User user = findUser(id);
        user.setActive(false);
        return toResponse(userRepository.save(user));
    }

    private User findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(), user.getFullName(), user.getEmail(), user.getPhoneNumber(),
                user.getActive(), user.getCreatedAt(), user.getUpdatedAt());
    }
}
