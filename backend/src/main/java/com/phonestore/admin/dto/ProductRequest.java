package com.phonestore.admin.dto;

import com.phonestore.catalog.model.ProductType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProductRequest(
        @NotBlank @Size(max = 180) String name,
        @NotBlank @Size(max = 200) @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$") String slug,
        @Size(max = 100) String model,
        @Size(max = 3000) String description,
        @Size(max = 1000) String imageUrl,
        @NotNull Long brandId,
        @NotNull Long categoryId,
        ProductType productType) {

    public ProductRequest {
        if (productType == null) {
            productType = ProductType.PHONE;
        }
    }

    public ProductRequest(
            String name,
            String slug,
            String model,
            String description,
            String imageUrl,
            Long brandId,
            Long categoryId) {
        this(name, slug, model, description, imageUrl, brandId, categoryId, ProductType.PHONE);
    }
}
