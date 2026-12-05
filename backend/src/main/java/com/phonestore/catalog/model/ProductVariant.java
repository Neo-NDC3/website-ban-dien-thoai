package com.phonestore.catalog.model;

import java.math.BigDecimal;

import org.hibernate.annotations.BatchSize;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_variants", indexes = {
        @Index(name = "idx_variants_product_active_price", columnList = "product_id,active,price")
})
@BatchSize(size = 50)
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String sku;

    @Column(nullable = false, length = 60)
    private String color;

    @Column(nullable = false, length = 60)
    private String storage;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(length = 1000)
    private String imageUrl;

    @Column(nullable = false)
    private int stock;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    protected ProductVariant() {
    }

    public ProductVariant(
            String sku,
            String color,
            String storage,
            BigDecimal price,
            String imageUrl,
            int stock,
            Product product) {
        this.sku = sku;
        this.color = color;
        this.storage = storage;
        this.price = price;
        this.imageUrl = imageUrl;
        this.stock = stock;
        this.product = product;
    }

    public Long getId() {
        return id;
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

    public BigDecimal getPrice() {
        return price;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public int getStock() {
        return stock;
    }

    public boolean isActive() {
        return active;
    }

    public Product getProduct() {
        return product;
    }

    public void decreaseStock(int quantity) {
        if (quantity < 1 || stock < quantity) {
            throw new IllegalArgumentException("Insufficient stock");
        }
        stock -= quantity;
    }

    public void increaseStock(int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        stock = Math.addExact(stock, quantity);
    }

    public void update(
            String sku,
            String color,
            String storage,
            BigDecimal price,
            String imageUrl,
            int stock) {
        this.sku = sku;
        this.color = color;
        this.storage = storage;
        this.price = price;
        this.imageUrl = imageUrl;
        this.stock = stock;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
