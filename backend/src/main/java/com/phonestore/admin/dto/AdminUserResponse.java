package com.phonestore.admin.dto;

import java.time.Instant;

import com.phonestore.auth.model.UserRole;

public record AdminUserResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        UserRole role,
        boolean active,
        Instant createdAt) {
}
