package com.phonestore.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateOrderItemRequest(
        @NotNull @Min(1) Long variantId,
        @Min(1) @Max(99) int quantity) {
}
