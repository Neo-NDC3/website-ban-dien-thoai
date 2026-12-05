package com.phonestore.admin.dto;

import com.phonestore.order.model.OrderStatus;

import jakarta.validation.constraints.NotNull;

public record OrderStatusRequest(@NotNull OrderStatus status) {
}
