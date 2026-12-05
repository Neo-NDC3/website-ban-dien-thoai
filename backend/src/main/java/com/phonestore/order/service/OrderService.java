package com.phonestore.order.service;

import java.util.List;

import com.phonestore.order.dto.CreateCounterSaleRequest;
import com.phonestore.order.dto.CreateOrderRequest;
import com.phonestore.order.dto.OrderResponse;

public interface OrderService {

    OrderResponse createOrder(String customerEmail, CreateOrderRequest request);

    OrderResponse createCounterSale(String employeeEmail, CreateCounterSaleRequest request);

    List<OrderResponse> getCustomerOrders(String customerEmail);

    OrderResponse cancelCustomerOrder(String customerEmail, Long orderId);

    OrderResponse confirmDelivery(String customerEmail, Long orderId);
}
