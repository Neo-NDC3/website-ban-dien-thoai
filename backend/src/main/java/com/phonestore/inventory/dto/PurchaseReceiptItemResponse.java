package com.phonestore.inventory.dto;

import java.math.BigDecimal;

public record PurchaseReceiptItemResponse(
        Long variantId,
        String productName,
        String sku,
        String color,
        String storage,
        int quantity,
        BigDecimal unitCost,
        BigDecimal lineTotal) {
}
