package com.phonestore.support.dto;

import jakarta.validation.constraints.Size;

public record SupportMessageRequest(
        @Size(max = 1000, message = "Tin nhắn tối đa 1000 ký tự")
        String content,
        @Size(max = 1000)
        String imageUrl) {
}
