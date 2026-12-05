package com.phonestore.order.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.order.dto.CreateOrderRequest;
import com.phonestore.order.dto.OrderResponse;
import com.phonestore.order.service.OrderService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/orders")
@Validated
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @AuthenticationPrincipal UserDetails customer,
            @Valid @RequestBody CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createOrder(customer.getUsername(), request));
    }

    @GetMapping
    public List<OrderResponse> getMyOrders(@AuthenticationPrincipal UserDetails customer) {
        return orderService.getCustomerOrders(customer.getUsername());
    }

    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancelOrder(
            @AuthenticationPrincipal UserDetails customer,
            @PathVariable @Min(1) Long orderId) {
        return orderService.cancelCustomerOrder(customer.getUsername(), orderId);
    }

    @PostMapping("/{orderId}/confirm-delivery")
    public OrderResponse confirmDelivery(
            @AuthenticationPrincipal UserDetails customer,
            @PathVariable @Min(1) Long orderId) {
        return orderService.confirmDelivery(customer.getUsername(), orderId);
    }
}
