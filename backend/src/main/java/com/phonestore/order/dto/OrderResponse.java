package com.phonestore.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.phonestore.order.model.OrderChannel;
import com.phonestore.order.model.OrderStatus;
import com.phonestore.order.model.PaymentMethod;

public record OrderResponse(
        Long id,
        String orderNumber,
        OrderStatus status,
        PaymentMethod paymentMethod,
        BigDecimal totalAmount,
        String recipientName,
        String phone,
        String shippingAddress,
        Instant createdAt,
        List<OrderItemResponse> items,
        OrderChannel channel,
        Long customerId,
        String createdByEmployeeName,
        String couponCode,
        BigDecimal discountAmount,
        String customerNote,
        List<OrderStatusHistoryResponse> statusHistory) {

    public OrderResponse(
            Long id,
            String orderNumber,
            OrderStatus status,
            PaymentMethod paymentMethod,
            BigDecimal totalAmount,
            String recipientName,
            String phone,
            String shippingAddress,
            Instant createdAt,
            List<OrderItemResponse> items,
            OrderChannel channel,
            Long customerId,
            String createdByEmployeeName) {
        this(id, orderNumber, status, paymentMethod, totalAmount, recipientName, phone, shippingAddress,
                createdAt, items, channel, customerId, createdByEmployeeName, null, BigDecimal.ZERO, null, List.of());
    }

    public OrderResponse(
            Long id,
            String orderNumber,
            OrderStatus status,
            PaymentMethod paymentMethod,
            BigDecimal totalAmount,
            String recipientName,
            String phone,
            String shippingAddress,
            Instant createdAt,
            List<OrderItemResponse> items,
            OrderChannel channel,
            Long customerId,
            String createdByEmployeeName,
            String couponCode,
            BigDecimal discountAmount,
            String customerNote) {
        this(id, orderNumber, status, paymentMethod, totalAmount, recipientName, phone, shippingAddress,
                createdAt, items, channel, customerId, createdByEmployeeName, couponCode, discountAmount,
                customerNote, List.of());
    }
}
