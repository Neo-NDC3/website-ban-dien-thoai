package com.phonestore.order.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.order.dto.CreateOrderItemRequest;
import com.phonestore.order.dto.CreateOrderRequest;
import com.phonestore.order.model.OrderStatus;
import com.phonestore.order.model.StoreOrder;
import com.phonestore.order.repository.ProductVariantOrderRepository;
import com.phonestore.order.repository.StoreOrderRepository;
import com.phonestore.promotion.dto.CouponQuoteResponse;
import com.phonestore.promotion.model.Promotion;
import com.phonestore.promotion.model.PromotionType;
import com.phonestore.promotion.service.PromotionConsumption;
import com.phonestore.promotion.service.PromotionService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

@ExtendWith(MockitoExtension.class)
class DefaultOrderServiceTest {

    @Mock
    private AccountUserRepository accountUserRepository;

    @Mock
    private ProductVariantOrderRepository productVariantRepository;

    @Mock
    private StoreOrderRepository storeOrderRepository;

    @Mock
    private PromotionService promotionService;

    @Mock
    private OrderCancellationService orderCancellationService;

    @Test
    void createsCodOrderUsingDatabasePriceAndDecrementsStock() {
        AccountUser customer = new AccountUser(
                "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER);
        ProductVariant variant = createVariant(1L, 5);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(customer));
        when(productVariantRepository.findActiveForCheckout(Set.of(1L))).thenReturn(List.of(variant));
        when(storeOrderRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        var result = service.createOrder("customer@example.com", request(1L, 2));

        assertEquals(new BigDecimal("1998.00"), result.totalAmount());
        assertEquals("COD", result.paymentMethod().name());
        assertEquals(2, result.items().get(0).quantity());
        assertEquals(new BigDecimal("999.00"), result.items().get(0).unitPrice());
        assertEquals(3, variant.getStock());
        verify(storeOrderRepository).save(any());
    }

    @Test
    void rejectsOrderWhenStockIsInsufficientWithoutSavingOrDecrementing() {
        ProductVariant variant = createVariant(1L, 1);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(new AccountUser(
                        "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER)));
        when(productVariantRepository.findActiveForCheckout(Set.of(1L))).thenReturn(List.of(variant));
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createOrder("customer@example.com", request(1L, 2)));

        assertEquals(409, exception.getStatusCode().value());
        assertEquals(1, variant.getStock());
        verifyNoInteractions(storeOrderRepository);
    }

    @Test
    void rejectsOrderWhenServerTotalDiffersFromCustomerReviewedTotal() {
        ProductVariant variant = createVariant(1L, 5);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(new AccountUser(
                        "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER)));
        when(productVariantRepository.findActiveForCheckout(Set.of(1L))).thenReturn(List.of(variant));
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);
        var request = new CreateOrderRequest(
                "Test Customer",
                "0900000000",
                "1 Test Street",
                List.of(new CreateOrderItemRequest(1L, 2)),
                null,
                null,
                new BigDecimal("1997.00"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createOrder("customer@example.com", request));

        assertEquals(409, exception.getStatusCode().value());
        assertEquals(5, variant.getStock());
        verifyNoInteractions(storeOrderRepository);
    }

    @Test
    void rejectsDuplicateVariantsInOneOrder() {
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);
        var request = new CreateOrderRequest(
                "Test Customer",
                "0900000000",
                "1 Test Street",
                List.of(new CreateOrderItemRequest(1L, 1), new CreateOrderItemRequest(1L, 2)));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createOrder("customer@example.com", request));

        assertEquals(400, exception.getStatusCode().value());
        verifyNoInteractions(accountUserRepository, productVariantRepository, storeOrderRepository);
    }

    @Test
    void appliesAndPersistsCouponDiscountOnOrder() {
        AccountUser customer = new AccountUser(
                "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER);
        ProductVariant variant = createVariant(1L, 5);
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
        var quote = new CouponQuoteResponse(
                "SAVE20", new BigDecimal("1998.00"), new BigDecimal("399.60"), new BigDecimal("1598.40"));
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(customer));
        when(productVariantRepository.findActiveForCheckout(Set.of(1L))).thenReturn(List.of(variant));
        when(promotionService.consumeCoupon(eq("SAVE20"), anyList(), anyMap(), eq(new BigDecimal("1998.00"))))
                .thenReturn(new PromotionConsumption(promotion, quote));
        when(storeOrderRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        var result = service.createOrder("customer@example.com", new CreateOrderRequest(
                "Test Customer",
                "0900000000",
                "1 Test Street",
                List.of(new CreateOrderItemRequest(1L, 2)),
                "SAVE20",
                "  Giao sau 5 giờ chiều  "));

        assertEquals(new BigDecimal("1598.40"), result.totalAmount());
        assertEquals(new BigDecimal("399.60"), result.discountAmount());
        assertEquals("SAVE20", result.couponCode());
        assertEquals("Giao sau 5 giờ chiều", result.customerNote());
        assertEquals(1, result.statusHistory().size());
        assertEquals(OrderStatus.PENDING, result.statusHistory().get(0).status());
        assertEquals(3, variant.getStock());
        verify(promotionService).consumeCoupon(eq("SAVE20"), anyList(), anyMap(), eq(new BigDecimal("1998.00")));
    }

    @Test
    void customerCanCancelTheirOwnOrder() {
        AccountUser customer = new AccountUser(
                "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER);
        ReflectionTestUtils.setField(customer, "id", 42L);
        StoreOrder order = new StoreOrder(
                customer, "Test Customer", "0900000000", "1 Test Street", new BigDecimal("999.00"));
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(customer));
        when(storeOrderRepository.findByIdAndCustomerIdForUpdate(7L, 42L))
                .thenReturn(Optional.of(order));
        doAnswer(invocation -> {
            order.changeStatus(OrderStatus.CANCELLED);
            return null;
        }).when(orderCancellationService).cancel(order);
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        var response = service.cancelCustomerOrder("customer@example.com", 7L);

        assertEquals(OrderStatus.CANCELLED, response.status());
        verify(orderCancellationService).cancel(order);
    }

    @Test
    void customerCannotCancelAnotherCustomersOrder() {
        AccountUser customer = new AccountUser(
                "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER);
        ReflectionTestUtils.setField(customer, "id", 42L);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(customer));
        when(storeOrderRepository.findByIdAndCustomerIdForUpdate(7L, 42L))
                .thenReturn(Optional.empty());
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.cancelCustomerOrder("customer@example.com", 7L));

        assertEquals(404, exception.getStatusCode().value());
        verifyNoInteractions(orderCancellationService);
    }

    @Test
    void customerCanConfirmDeliveryOfTheirShippedOrder() {
        AccountUser customer = new AccountUser(
                "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER);
        ReflectionTestUtils.setField(customer, "id", 42L);
        StoreOrder order = new StoreOrder(
                customer, "Test Customer", "0900000000", "1 Test Street", new BigDecimal("999.00"));
        order.changeStatus(OrderStatus.CONFIRMED);
        order.changeStatus(OrderStatus.SHIPPED);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(customer));
        when(storeOrderRepository.findByIdAndCustomerIdForUpdate(7L, 42L))
                .thenReturn(Optional.of(order));
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        var response = service.confirmDelivery("customer@example.com", 7L);

        assertEquals(OrderStatus.DELIVERED, response.status());
        assertEquals(4, response.statusHistory().size());
    }

    @Test
    void customerCannotConfirmDeliveryBeforeShipment() {
        AccountUser customer = new AccountUser(
                "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER);
        ReflectionTestUtils.setField(customer, "id", 42L);
        StoreOrder order = new StoreOrder(
                customer, "Test Customer", "0900000000", "1 Test Street", new BigDecimal("999.00"));
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(customer));
        when(storeOrderRepository.findByIdAndCustomerIdForUpdate(7L, 42L))
                .thenReturn(Optional.of(order));
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.confirmDelivery("customer@example.com", 7L));

        assertEquals(409, exception.getStatusCode().value());
        assertEquals(OrderStatus.PENDING, order.getStatus());
    }

    @Test
    void customerCannotConfirmAnotherCustomersOrder() {
        AccountUser customer = new AccountUser(
                "Test Customer", "customer@example.com", "hashed-password", UserRole.CUSTOMER);
        ReflectionTestUtils.setField(customer, "id", 42L);
        when(accountUserRepository.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(Optional.of(customer));
        when(storeOrderRepository.findByIdAndCustomerIdForUpdate(7L, 42L))
                .thenReturn(Optional.empty());
        var service = new DefaultOrderService(
                accountUserRepository, productVariantRepository, storeOrderRepository, promotionService,
                orderCancellationService);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.confirmDelivery("customer@example.com", 7L));

        assertEquals(404, exception.getStatusCode().value());
    }

    private ProductVariant createVariant(Long id, int stock) {
        Brand brand = new Brand("Test Brand", "test-brand");
        Category category = new Category("Test Category", "test-category", null);
        Product product = new Product("Test Phone", "test-phone", null, null, null, brand, category);
        ProductVariant variant = new ProductVariant(
                "TEST-SKU", "Black", "128GB", new BigDecimal("999.00"), null, stock, product);
        ReflectionTestUtils.setField(variant, "id", id);
        return variant;
    }

    private CreateOrderRequest request(Long variantId, int quantity) {
        return new CreateOrderRequest(
                "Test Customer",
                "0900000000",
                "1 Test Street",
                List.of(new CreateOrderItemRequest(variantId, quantity)));
    }
}
