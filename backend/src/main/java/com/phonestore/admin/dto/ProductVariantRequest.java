package com.phonestore.admin.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductVariantRequest(
        @NotBlank @Size(max = 80) String sku,
        @NotBlank @Size(max = 60) String color,
        @NotBlank @Size(max = 60) String storage,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @Size(max = 1000) String imageUrl,
        @NotNull @Min(0) Integer stock) {
}
