package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.UserCreateRequest;
import com.bolsauda.backend.dto.request.UserUpdateRequest;
import com.bolsauda.backend.dto.response.UserResponse;

import java.util.List;
import java.util.UUID;

public interface UserService {

    UserResponse createUser(UserCreateRequest request);

    UserResponse getUserById(UUID id);

    List<UserResponse> getAllUsers();

    UserResponse updateUser(UUID id, UserUpdateRequest request);

    UserResponse deactivateUser(UUID id);
}
