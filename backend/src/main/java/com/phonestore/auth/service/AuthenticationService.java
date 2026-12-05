package com.phonestore.auth.service;

import com.phonestore.auth.dto.AuthResponse;
import com.phonestore.auth.dto.LoginRequest;
import com.phonestore.auth.dto.RegisterRequest;

public interface AuthenticationService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
