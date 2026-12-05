package com.phonestore.order.dto;

import java.time.Instant;

import com.phonestore.order.model.OrderStatus;

public record OrderStatusHistoryResponse(OrderStatus status, Instant changedAt) {
}
