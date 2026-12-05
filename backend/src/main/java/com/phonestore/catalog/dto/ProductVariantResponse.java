package com.phonestore.catalog.dto;

import java.math.BigDecimal;

public record ProductVariantResponse(
        Long id,
        String sku,
        String color,
        String storage,
        BigDecimal price,
        String imageUrl,
        int stock) {
}
