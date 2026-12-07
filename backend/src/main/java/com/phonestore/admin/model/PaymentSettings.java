package com.phonestore.admin.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "payment_settings")
public class PaymentSettings {

    @Id
    private Long id = 1L;

    @Column(nullable = false, length = 120)
    private String bankName = "MB Bank";

    @Column(nullable = false, length = 60)
    private String accountNumber = "0987654321";

    @Column(nullable = false, length = 120)
    private String accountHolder = "PHONESTORE";

    @Column(length = 1000)
    private String qrImageUrl;

    public PaymentSettings() {
    }

    public void update(String bankName, String accountNumber, String accountHolder, String qrImageUrl) {
        this.bankName = bankName;
        this.accountNumber = accountNumber;
        this.accountHolder = accountHolder;
        this.qrImageUrl = qrImageUrl;
    }

    public Long getId() {
        return id;
    }

    public String getBankName() {
        return bankName;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountHolder() {
        return accountHolder;
    }

    public String getQrImageUrl() {
        return qrImageUrl;
    }
}
