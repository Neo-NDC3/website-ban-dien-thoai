package com.phonestore.order.model;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StoreOrderStatusHistoryTest {

    @Test
    void recordsInitialAndAllowedStatusChangesOnly() {
        StoreOrder order = new StoreOrder(
                null,
                null,
                "Test Customer",
                "0900000000",
                "1 Test Street",
                BigDecimal.ZERO,
                PaymentMethod.COD,
                OrderChannel.ONLINE,
                OrderStatus.PENDING);

        assertTrue(order.changeStatus(OrderStatus.CONFIRMED));
        assertTrue(order.changeStatus(OrderStatus.SHIPPED));
        assertFalse(order.changeStatus(OrderStatus.CANCELLED));

        assertEquals(
                List.of(OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.SHIPPED),
                order.getStatusHistory().stream().map(OrderStatusHistory::getStatus).toList());
        assertTrue(order.getStatusHistory().get(0).getChangedAt()
                .isBefore(order.getStatusHistory().get(1).getChangedAt())
                || order.getStatusHistory().get(0).getChangedAt()
                        .equals(order.getStatusHistory().get(1).getChangedAt()));
    }
}
