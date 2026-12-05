package com.phonestore.order.service;

import java.math.BigDecimal;
import java.util.List;

import com.phonestore.order.dto.OrderItemResponse;
import com.phonestore.order.dto.OrderResponse;
import com.phonestore.order.dto.OrderStatusHistoryResponse;
import com.phonestore.order.model.StoreOrder;

public final class OrderResponseMapper {

    private OrderResponseMapper() {
    }

    public static OrderResponse toResponse(StoreOrder order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(item -> {
                    BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                    String imageUrl = item.getVariant().getImageUrl() != null
                            ? item.getVariant().getImageUrl()
                            : item.getVariant().getProduct().getImageUrl();
                    return new OrderItemResponse(
                            item.getVariant().getId(),
                            item.getProductName(),
                            item.getSku(),
                            item.getColor(),
                            item.getStorage(),
                            item.getQuantity(),
                            item.getUnitPrice(),
                            lineTotal,
                            imageUrl);
                })
                .toList();
        List<OrderStatusHistoryResponse> statusHistory = order.getStatusHistory().stream()
                .map(entry -> new OrderStatusHistoryResponse(entry.getStatus(), entry.getChangedAt()))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getTotalAmount(),
                order.getRecipientName(),
                order.getPhone(),
                order.getShippingAddress(),
                order.getCreatedAt(),
                items,
                order.getChannel(),
                order.getCustomer() == null ? null : order.getCustomer().getId(),
                order.getCreatedByEmployee() == null ? null : order.getCreatedByEmployee().getFullName(),
                order.getCouponCode(),
                order.getDiscountAmount(),
                order.getCustomerNote(),
                statusHistory);
    }
}
