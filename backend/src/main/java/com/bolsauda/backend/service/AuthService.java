package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.LoginRequest;
import com.bolsauda.backend.dto.request.RegisterRequest;
import com.bolsauda.backend.dto.response.AuthResponse;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
