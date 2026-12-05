package com.phonestore.order.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.order.dto.CreateCounterSaleRequest;
import com.phonestore.order.dto.OrderResponse;
import com.phonestore.order.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/staff/sales")
public class StaffSaleController {

    private final OrderService orderService;

    public StaffSaleController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createCounterSale(
            @AuthenticationPrincipal UserDetails employee,
            @Valid @RequestBody CreateCounterSaleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createCounterSale(employee.getUsername(), request));
    }
}
