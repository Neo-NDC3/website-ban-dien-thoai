package com.phonestore.support.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupportMessageRequest(
        @NotBlank(message = "Vui lòng nhập nội dung tin nhắn")
        @Size(max = 1000, message = "Tin nhắn tối đa 1000 ký tự")
        String content) {
}
