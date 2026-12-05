package com.phonestore.order.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.ProductVariantRepository;
import com.phonestore.order.model.OrderChannel;
import com.phonestore.order.model.OrderStatus;
import com.phonestore.order.model.PaymentMethod;
import com.phonestore.order.model.StoreOrder;
import com.phonestore.order.model.StoreOrderItem;
import com.phonestore.promotion.model.Promotion;
import com.phonestore.promotion.model.PromotionType;
import com.phonestore.promotion.service.PromotionService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderCancellationServiceTest {

    @Mock
    private ProductVariantRepository variantRepository;

    @Mock
    private PromotionService promotionService;

    @Test
    void cancellationRestoresInventoryAndCouponUse() {
        ProductVariant variant = createVariant();
        Promotion promotion = new Promotion(
                "Test promotion",
                "SAVE20",
                null,
                PromotionType.PERCENTAGE,
                new BigDecimal("20"),
                BigDecimal.ZERO,
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                10);
        ReflectionTestUtils.setField(promotion, "id", 12L);
        StoreOrder order = new StoreOrder(
                new AccountUser("Test Customer", "customer@example.com", "hash", UserRole.CUSTOMER),
                null,
                "Test Customer",
                "0900000000",
                "1 Test Street",
                new BigDecimal("1598.40"),
                PaymentMethod.COD,
                OrderChannel.ONLINE,
                OrderStatus.CONFIRMED,
                promotion,
                new BigDecimal("399.60"));
        order.addItem(new StoreOrderItem(
                variant, "Test Phone", "TEST-SKU", "Black", "128GB", 2, new BigDecimal("999.00")));
        when(variantRepository.findAllForUpdate(List.of(1L))).thenReturn(List.of(variant));
        var service = new OrderCancellationService(variantRepository, promotionService);

        service.cancel(order);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(2, variant.getStock());
        verify(promotionService).releaseCouponUse(12L);
    }

    @Test
    void shippedOrderCannotBeCancelledOrRestocked() {
        ProductVariant variant = createVariant();
        StoreOrder order = new StoreOrder(
                null, "Test Customer", "0900000000", "1 Test Street", new BigDecimal("1998.00"));
        order.addItem(new StoreOrderItem(
                variant, "Test Phone", "TEST-SKU", "Black", "128GB", 2, new BigDecimal("999.00")));
        order.changeStatus(OrderStatus.CONFIRMED);
        order.changeStatus(OrderStatus.SHIPPED);
        var service = new OrderCancellationService(variantRepository, promotionService);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.cancel(order));

        assertEquals(409, exception.getStatusCode().value());
        assertEquals(OrderStatus.SHIPPED, order.getStatus());
        assertEquals(0, variant.getStock());
        verifyNoInteractions(variantRepository, promotionService);
    }

    private ProductVariant createVariant() {
        Brand brand = new Brand("Test Brand", "test-brand");
        Category category = new Category("Test Category", "test-category", null);
        Product product = new Product("Test Phone", "test-phone", null, null, null, brand, category);
        ProductVariant variant = new ProductVariant(
                "TEST-SKU", "Black", "128GB", new BigDecimal("999.00"), null, 0, product);
        ReflectionTestUtils.setField(variant, "id", 1L);
        return variant;
    }
}
