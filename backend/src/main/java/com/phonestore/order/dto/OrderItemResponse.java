package com.phonestore.order.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long variantId,
        String productName,
        String sku,
        String color,
        String storage,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        String imageUrl) {
}
