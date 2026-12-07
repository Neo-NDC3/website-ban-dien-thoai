package com.phonestore.admin.dto;

public record PaymentSettingsResponse(
        String bankName,
        String accountNumber,
        String accountHolder,
        String qrImageUrl) {
}
