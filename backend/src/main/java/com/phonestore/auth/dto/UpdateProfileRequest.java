package com.phonestore.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 120) String fullName,
        @Size(max = 30) @Pattern(regexp = "^(?:|(?=.*\\d)[0-9+\\x28\\x29 \\x2D]{8,30})$") String phone,
        @Size(max = 500) String defaultShippingAddress) {
}
