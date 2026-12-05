package com.phonestore.catalog.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_products_active_name", columnList = "active,name"),
        @Index(name = "idx_products_brand", columnList = "brand_id"),
        @Index(name = "idx_products_category", columnList = "category_id")
})
@BatchSize(size = 50)
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(nullable = false, unique = true, length = 200)
    private String slug;

    @Column(length = 100)
    private String model;

    @Column(length = 3000)
    private String description;

    @Column(length = 1000)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) not null default 'PHONE'")
    private ProductType productType = ProductType.PHONE;

    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false)
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
    private List<ProductVariant> variants = new ArrayList<>();

    protected Product() {
    }

    public Product(
            String name,
            String slug,
            String model,
            String description,
            String imageUrl,
            Brand brand,
            Category category) {
        this(name, slug, model, description, imageUrl, brand, category, ProductType.PHONE);
    }

    public Product(
            String name,
            String slug,
            String model,
            String description,
            String imageUrl,
            Brand brand,
            Category category,
            ProductType productType) {
        this.name = name;
        this.slug = slug;
        this.model = model;
        this.description = description;
        this.imageUrl = imageUrl;
        this.brand = brand;
        this.category = category;
        this.productType = productType == null ? ProductType.PHONE : productType;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getModel() {
        return model;
    }

    public String getDescription() {
        return description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public ProductType getProductType() {
        return productType;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Brand getBrand() {
        return brand;
    }

    public Category getCategory() {
        return category;
    }

    public List<ProductVariant> getVariants() {
        return variants;
    }

    public void addVariant(ProductVariant variant) {
        variants.add(variant);
    }

    public void update(
            String name,
            String slug,
            String model,
            String description,
            String imageUrl,
            Brand brand,
            Category category,
            ProductType productType) {
        this.name = name;
        this.slug = slug;
        this.model = model;
        this.description = description;
        this.imageUrl = imageUrl;
        this.brand = brand;
        this.category = category;
        this.productType = productType == null ? ProductType.PHONE : productType;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
