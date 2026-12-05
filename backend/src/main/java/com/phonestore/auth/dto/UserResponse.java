package com.phonestore.auth.dto;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String role,
        String defaultShippingAddress) {
}
