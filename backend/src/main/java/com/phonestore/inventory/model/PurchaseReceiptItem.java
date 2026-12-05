package com.phonestore.inventory.model;

import java.math.BigDecimal;

import com.phonestore.catalog.model.ProductVariant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "purchase_receipt_items")
public class PurchaseReceiptItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receipt_id", nullable = false)
    private PurchaseReceipt receipt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(nullable = false, length = 180)
    private String productName;

    @Column(nullable = false, length = 80)
    private String sku;

    @Column(nullable = false, length = 60)
    private String color;

    @Column(nullable = false, length = 60)
    private String storage;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal unitCost;

    protected PurchaseReceiptItem() {
    }

    public PurchaseReceiptItem(
            ProductVariant variant,
            String productName,
            String sku,
            String color,
            String storage,
            int quantity,
            BigDecimal unitCost) {
        this.variant = variant;
        this.productName = productName;
        this.sku = sku;
        this.color = color;
        this.storage = storage;
        this.quantity = quantity;
        this.unitCost = unitCost;
    }

    void setReceipt(PurchaseReceipt receipt) {
        this.receipt = receipt;
    }

    public Long getId() {
        return id;
    }

    public ProductVariant getVariant() {
        return variant;
    }

    public String getProductName() {
        return productName;
    }

    public String getSku() {
        return sku;
    }

    public String getColor() {
        return color;
    }

    public String getStorage() {
        return storage;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }
}
