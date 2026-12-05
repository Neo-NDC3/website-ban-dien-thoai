package com.phonestore.promotion.dto;

import java.util.List;

import com.phonestore.order.dto.CreateOrderItemRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record CouponValidationRequest(
        @NotBlank @Size(max = 40) String code,
        @NotEmpty @Size(max = 50) List<@Valid CreateOrderItemRequest> items) {
}
