package com.phonestore.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

import com.phonestore.catalog.model.ProductType;

public record ProductResponse(
        Long id,
        String name,
        String slug,
        String model,
        String description,
        String imageUrl,
        ProductType productType,
        BrandResponse brand,
        CategoryResponse category,
        BigDecimal startingPrice,
        List<ProductVariantResponse> variants,
        double averageRating,
        long reviewCount) {
}
