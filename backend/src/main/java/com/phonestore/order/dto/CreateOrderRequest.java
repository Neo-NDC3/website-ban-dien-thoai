package com.phonestore.order.dto;

import java.math.BigDecimal;
import java.util.List;

import com.phonestore.order.model.PaymentMethod;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
        @NotBlank @Size(max = 120) String recipientName,
        @NotBlank @Pattern(regexp = "^[0-9+\\x28\\x29 \\x2D]{8,30}$") String phone,
        @NotBlank @Size(max = 500) String shippingAddress,
        @NotEmpty @Size(max = 50) List<@Valid CreateOrderItemRequest> items,
        @Size(max = 40) String couponCode,
        @Size(max = 500) String customerNote,
        @DecimalMin("0.00") BigDecimal expectedTotalAmount,
        PaymentMethod paymentMethod) {

    public CreateOrderRequest(
            String recipientName,
            String phone,
            String shippingAddress,
            List<CreateOrderItemRequest> items,
            String couponCode,
            String customerNote,
            BigDecimal expectedTotalAmount) {
        this(recipientName, phone, shippingAddress, items, couponCode, customerNote, expectedTotalAmount, PaymentMethod.COD);
    }

    public CreateOrderRequest(
            String recipientName,
            String phone,
            String shippingAddress,
            List<CreateOrderItemRequest> items,
            String couponCode,
            String customerNote) {
        this(recipientName, phone, shippingAddress, items, couponCode, customerNote, null, PaymentMethod.COD);
    }

    public CreateOrderRequest(
            String recipientName,
            String phone,
            String shippingAddress,
            List<CreateOrderItemRequest> items,
            String couponCode) {
        this(recipientName, phone, shippingAddress, items, couponCode, null, null, PaymentMethod.COD);
    }

    public CreateOrderRequest(
            String recipientName,
            String phone,
            String shippingAddress,
            List<CreateOrderItemRequest> items) {
        this(recipientName, phone, shippingAddress, items, null, null, null, PaymentMethod.COD);
    }
}
