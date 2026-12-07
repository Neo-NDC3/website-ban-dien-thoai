package com.phonestore.admin.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.admin.dto.PaymentSettingsRequest;
import com.phonestore.admin.dto.PaymentSettingsResponse;
import com.phonestore.admin.model.PaymentSettings;
import com.phonestore.admin.repository.PaymentSettingsRepository;

import jakarta.validation.Valid;

@RestController
public class PaymentSettingsController {

    private static final Long SETTINGS_ID = 1L;
    private final PaymentSettingsRepository repository;

    public PaymentSettingsController(PaymentSettingsRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/api/payment-settings")
    @Transactional(readOnly = true)
    public PaymentSettingsResponse getPaymentSettings() {
        PaymentSettings settings = repository.findById(SETTINGS_ID).orElseGet(PaymentSettings::new);
        return toResponse(settings);
    }

    @PutMapping("/api/admin/payment-settings")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public PaymentSettingsResponse updatePaymentSettings(@Valid @RequestBody PaymentSettingsRequest request) {
        PaymentSettings settings = repository.findById(SETTINGS_ID).orElseGet(PaymentSettings::new);
        String qrUrl = request.qrImageUrl() == null || request.qrImageUrl().isBlank()
                ? null
                : request.qrImageUrl().trim();
        settings.update(
                request.bankName().trim(),
                request.accountNumber().trim(),
                request.accountHolder().trim(),
                qrUrl);
        return toResponse(repository.save(settings));
    }

    private PaymentSettingsResponse toResponse(PaymentSettings settings) {
        return new PaymentSettingsResponse(
                settings.getBankName(),
                settings.getAccountNumber(),
                settings.getAccountHolder(),
                settings.getQrImageUrl());
    }
}
