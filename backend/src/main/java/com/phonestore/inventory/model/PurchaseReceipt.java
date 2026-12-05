package com.phonestore.inventory.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import com.phonestore.auth.model.AccountUser;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "purchase_receipts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_purchase_receipts_number", columnNames = "receipt_number")
})
public class PurchaseReceipt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String receiptNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "supplier_id", nullable = true)
    private Supplier legacySupplier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "received_by_employee_id", nullable = false)
    private AccountUser receivedByEmployee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReceiptStatus status = ReceiptStatus.DRAFT;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column
    private Instant receivedAt;

    @OneToMany(mappedBy = "receipt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseReceiptItem> items = new ArrayList<>();

    protected PurchaseReceipt() {
    }

    public PurchaseReceipt(AccountUser receivedByEmployee, BigDecimal totalAmount) {
        this.receiptNumber = UUID.randomUUID().toString();
        this.receivedByEmployee = receivedByEmployee;
        this.totalAmount = totalAmount;
    }

    public void addItem(PurchaseReceiptItem item) {
        items.add(item);
        item.setReceipt(this);
    }

    public boolean receive(Instant receivedAt) {
        if (status != ReceiptStatus.DRAFT) {
            return false;
        }
        status = ReceiptStatus.RECEIVED;
        this.receivedAt = receivedAt;
        return true;
    }

    public boolean cancel() {
        if (status != ReceiptStatus.DRAFT) {
            return false;
        }
        status = ReceiptStatus.CANCELLED;
        return true;
    }

    public Long getId() {
        return id;
    }

    public String getReceiptNumber() {
        return receiptNumber;
    }

    public AccountUser getReceivedByEmployee() {
        return receivedByEmployee;
    }

    public ReceiptStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public List<PurchaseReceiptItem> getItems() {
        return items;
    }
}
