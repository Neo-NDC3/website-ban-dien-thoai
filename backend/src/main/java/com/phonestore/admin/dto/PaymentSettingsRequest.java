package com.phonestore.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentSettingsRequest(
        @NotBlank(message = "Vui lòng nhập tên ngân hàng")
        @Size(max = 120)
        String bankName,
        @NotBlank(message = "Vui lòng nhập số tài khoản")
        @Size(max = 60)
        String accountNumber,
        @NotBlank(message = "Vui lòng nhập tên chủ tài khoản")
        @Size(max = 120)
        String accountHolder,
        @Size(max = 1000)
        String qrImageUrl) {
}
