package com.phonestore.admin.dto;

import java.util.List;

import com.phonestore.catalog.model.ProductType;

public record AdminProductResponse(
        Long id,
        String name,
        String slug,
        String model,
        String description,
        String imageUrl,
        ProductType productType,
        Long brandId,
        String brandName,
        Long categoryId,
        String categoryName,
        boolean active,
        List<AdminVariantResponse> variants) {
}
