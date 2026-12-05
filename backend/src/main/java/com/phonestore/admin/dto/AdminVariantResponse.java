package com.phonestore.admin.dto;

import java.math.BigDecimal;

public record AdminVariantResponse(
        Long id,
        String sku,
        String color,
        String storage,
        BigDecimal price,
        String imageUrl,
        int stock,
        boolean active) {
}
