package com.phonestore.promotion.service;

import com.phonestore.promotion.dto.CouponQuoteResponse;
import com.phonestore.promotion.model.Promotion;

public record PromotionConsumption(Promotion promotion, CouponQuoteResponse quote) {
}
