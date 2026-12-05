package com.phonestore.promotion.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.phonestore.promotion.model.PromotionType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PromotionRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Pattern(regexp = "(?i)[a-z0-9_-]{3,40}") String code,
        @Size(max = 500) String description,
        @NotNull PromotionType discountType,
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal discountValue,
        @NotNull @DecimalMin(value = "0.00") @Digits(integer = 12, fraction = 2) BigDecimal minimumOrderAmount,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @Positive Integer maxUses) {
}
