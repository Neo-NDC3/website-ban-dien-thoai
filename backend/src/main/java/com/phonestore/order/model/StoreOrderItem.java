package com.phonestore.order.model;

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
@Table(name = "order_items")
public class StoreOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private StoreOrder order;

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
    private BigDecimal unitPrice;

    protected StoreOrderItem() {
    }

    public StoreOrderItem(
            ProductVariant variant,
            String productName,
            String sku,
            String color,
            String storage,
            int quantity,
            BigDecimal unitPrice) {
        this.variant = variant;
        this.productName = productName;
        this.sku = sku;
        this.color = color;
        this.storage = storage;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    void setOrder(StoreOrder order) {
        this.order = order;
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

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }
}
