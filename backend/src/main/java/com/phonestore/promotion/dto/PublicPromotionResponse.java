package com.phonestore.promotion.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.phonestore.promotion.model.PromotionType;

public record PublicPromotionResponse(
        Long id,
        String name,
        String code,
        String description,
        PromotionType discountType,
        BigDecimal discountValue,
        BigDecimal minimumOrderAmount,
        LocalDate startDate,
        LocalDate endDate,
        Integer remainingUses) {
}
