package com.phonestore.admin.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.phonestore.admin.model.PaymentSettings;

public interface PaymentSettingsRepository extends JpaRepository<PaymentSettings, Long> {
}
