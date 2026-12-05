package com.phonestore.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.phonestore.inventory.model.ReceiptStatus;

public record PurchaseReceiptResponse(
        Long id,
        String receiptNumber,
        Long receivedByEmployeeId,
        String receivedByName,
        ReceiptStatus status,
        BigDecimal totalAmount,
        Instant createdAt,
        Instant receivedAt,
        List<PurchaseReceiptItemResponse> items) {
}
