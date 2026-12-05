package com.phonestore.order.dto;

import java.util.List;

import com.phonestore.order.model.CounterPaymentMethod;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCounterSaleRequest(
        @Min(1) Long customerId,
        @NotBlank @Size(max = 120) String recipientName,
        @NotBlank @Pattern(regexp = "^[0-9+\\x28\\x29 \\x2D]{8,30}$") String phone,
        @NotNull CounterPaymentMethod paymentMethod,
        @NotEmpty @Size(max = 50) List<@Valid CreateOrderItemRequest> items) {
}
