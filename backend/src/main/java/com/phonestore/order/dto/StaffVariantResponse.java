package com.phonestore.order.dto;

import java.math.BigDecimal;

public record StaffVariantResponse(
        Long id,
        String productName,
        String sku,
        String color,
        String storage,
        BigDecimal price,
        int stock) {
}
