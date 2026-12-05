package com.phonestore.auth.service;

import com.phonestore.auth.dto.UpdateProfileRequest;
import com.phonestore.auth.dto.UserResponse;

public interface ProfileService {

    UserResponse getProfile(String email);

    UserResponse updateProfile(String email, UpdateProfileRequest request);
}
