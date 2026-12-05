package com.phonestore.order.controller;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.phonestore.auth.service.JwtService;
import com.phonestore.config.SecurityConfig;
import com.phonestore.order.dto.OrderResponse;
import com.phonestore.order.model.OrderStatus;
import com.phonestore.order.model.OrderChannel;
import com.phonestore.order.model.PaymentMethod;
import com.phonestore.order.service.OrderService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@Import(SecurityConfig.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void orderCreationRequiresCustomerAuthentication() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(APPLICATION_JSON)
                        .content(validRequest()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotCreateCustomerOrders() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .with(user("employee@example.com").roles("EMPLOYEE"))
                        .contentType(APPLICATION_JSON)
                        .content(validRequest()))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffCannotViewCustomerOrderHistory() throws Exception {
        mockMvc.perform(get("/api/orders")
                        .with(user("employee@example.com").roles("EMPLOYEE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void authenticatedCustomerCanCreateCodOrder() throws Exception {
        when(orderService.createOrder(eq("customer@example.com"), any()))
                .thenReturn(new OrderResponse(
                        1L,
                        "order-number",
                        OrderStatus.PENDING,
                        PaymentMethod.COD,
                        new BigDecimal("1998.00"),
                        "Test Customer",
                        "0900000000",
                        "1 Test Street",
                        null,
                        List.of(),
                        OrderChannel.ONLINE,
                        null,
                        null));

        mockMvc.perform(post("/api/orders")
                        .with(user("customer@example.com").roles("CUSTOMER"))
                        .header(HttpHeaders.CONTENT_TYPE, APPLICATION_JSON)
                        .content(validRequest()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMethod").value("COD"))
                .andExpect(jsonPath("$.totalAmount").value(1998.00));

        verify(orderService).createOrder(eq("customer@example.com"), any());
    }

    @Test
    void customerCanRequestCancellationOfTheirOwnOrder() throws Exception {
        when(orderService.cancelCustomerOrder("customer@example.com", 1L))
                .thenReturn(new OrderResponse(
                        1L,
                        "order-number",
                        OrderStatus.CANCELLED,
                        PaymentMethod.COD,
                        new BigDecimal("1998.00"),
                        "Test Customer",
                        "0900000000",
                        "1 Test Street",
                        null,
                        List.of(),
                        OrderChannel.ONLINE,
                        null,
                        null));

        mockMvc.perform(post("/api/orders/1/cancel")
                        .with(user("customer@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        verify(orderService).cancelCustomerOrder("customer@example.com", 1L);
    }

    @Test
    void customerCanConfirmDeliveryOfTheirOrder() throws Exception {
        when(orderService.confirmDelivery("customer@example.com", 1L))
                .thenReturn(new OrderResponse(
                        1L,
                        "order-number",
                        OrderStatus.DELIVERED,
                        PaymentMethod.COD,
                        new BigDecimal("1998.00"),
                        "Test Customer",
                        "0900000000",
                        "1 Test Street",
                        null,
                        List.of(),
                        OrderChannel.ONLINE,
                        null,
                        null));

        mockMvc.perform(post("/api/orders/1/confirm-delivery")
                        .with(user("customer@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        verify(orderService).confirmDelivery("customer@example.com", 1L);
    }

    @Test
    void staffCannotUseCustomerOrderCancellationEndpoint() throws Exception {
        mockMvc.perform(post("/api/orders/1/cancel")
                        .with(user("employee@example.com").roles("EMPLOYEE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffCannotConfirmCustomerDelivery() throws Exception {
        mockMvc.perform(post("/api/orders/1/confirm-delivery")
                        .with(user("employee@example.com").roles("EMPLOYEE")))
                .andExpect(status().isForbidden());
    }

    private String validRequest() {
        return """
                {
                  "recipientName": "Test Customer",
                  "phone": "0900000000",
                  "shippingAddress": "1 Test Street",
                  "items": [{"variantId": 1, "quantity": 2}]
                }
                """;
    }
}
