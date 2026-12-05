package com.phonestore.promotion.dto;

import java.math.BigDecimal;

public record CouponQuoteResponse(
        String code,
        BigDecimal orderSubtotal,
        BigDecimal discountAmount,
        BigDecimal totalAmount) {
}
