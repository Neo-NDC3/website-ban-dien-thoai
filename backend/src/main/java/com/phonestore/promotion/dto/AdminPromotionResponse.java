package com.phonestore.promotion.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.phonestore.promotion.model.PromotionType;

public record AdminPromotionResponse(
        Long id,
        String name,
        String code,
        String description,
        PromotionType discountType,
        BigDecimal discountValue,
        BigDecimal minimumOrderAmount,
        LocalDate startDate,
        LocalDate endDate,
        Integer maxUses,
        int usedCount,
        boolean active) {
}
