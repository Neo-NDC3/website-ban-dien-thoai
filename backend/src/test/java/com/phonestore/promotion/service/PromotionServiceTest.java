package com.phonestore.promotion.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.catalog.model.Brand;
import com.phonestore.catalog.model.Category;
import com.phonestore.catalog.model.Product;
import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.order.dto.CreateOrderItemRequest;
import com.phonestore.order.repository.ProductVariantOrderRepository;
import com.phonestore.order.repository.StoreOrderRepository;
import com.phonestore.promotion.model.Promotion;
import com.phonestore.promotion.model.PromotionType;
import com.phonestore.promotion.repository.PromotionRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionServiceTest {

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private ProductVariantOrderRepository variantRepository;

    @Mock
    private StoreOrderRepository storeOrderRepository;

    private PromotionService promotionService;
    private Product eligibleProduct;
    private Product otherProduct;
    private ProductVariant eligibleVariant;
    private ProductVariant otherVariant;
    private Promotion promotion;

    @BeforeEach
    void setUp() {
        promotionService = new PromotionService(promotionRepository, variantRepository, storeOrderRepository);
        Brand brand = new Brand("Test Brand", "test-brand");
        Category category = new Category("Test Category", "test-category", null);
        eligibleProduct = new Product("Eligible Phone", "eligible-phone", null, null, null, brand, category);
        otherProduct = new Product("Other Phone", "other-phone", null, null, null, brand, category);
        ReflectionTestUtils.setField(eligibleProduct, "id", 1L);
        ReflectionTestUtils.setField(otherProduct, "id", 2L);
        eligibleVariant = new ProductVariant(
                "ELIGIBLE-SKU", "Black", "128GB", new BigDecimal("100.00"), null, 5, eligibleProduct);
        otherVariant = new ProductVariant(
                "OTHER-SKU", "Blue", "128GB", new BigDecimal("200.00"), null, 5, otherProduct);
        ReflectionTestUtils.setField(eligibleVariant, "id", 11L);
        ReflectionTestUtils.setField(otherVariant, "id", 22L);
        promotion = new Promotion(
                "Test promotion",
                "SAVE20",
                null,
                PromotionType.PERCENTAGE,
                new BigDecimal("20"),
                BigDecimal.ZERO,
                LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(1),
                10);
    }

    @Test
    void appliesPercentageDiscountToEveryProductAndUsesDatabasePrices() {
        when(variantRepository.findActiveForCheckout(Set.of(11L, 22L)))
                .thenReturn(List.of(eligibleVariant, otherVariant));
        when(promotionRepository.findByCodeForUpdate("SAVE20")).thenReturn(Optional.of(promotion));

        var quote = promotionService.validateCoupon(
                "save20",
                List.of(new CreateOrderItemRequest(11L, 2), new CreateOrderItemRequest(22L, 1)));

        assertEquals("SAVE20", quote.code());
        assertEquals(new BigDecimal("400.00"), quote.orderSubtotal());
        assertEquals(new BigDecimal("80.00"), quote.discountAmount());
        assertEquals(new BigDecimal("320.00"), quote.totalAmount());
        verify(promotionRepository).findByCodeForUpdate("SAVE20");
    }

    @Test
    void rejectsExpiredPromotion() {
        Promotion expired = new Promotion(
                "Expired promotion",
                "SAVE20",
                null,
                PromotionType.PERCENTAGE,
                new BigDecimal("20"),
                BigDecimal.ZERO,
                LocalDate.now().minusDays(5),
                LocalDate.now().minusDays(1),
                10);
        when(variantRepository.findActiveForCheckout(Set.of(11L))).thenReturn(List.of(eligibleVariant));
        when(promotionRepository.findByCodeForUpdate("SAVE20")).thenReturn(Optional.of(expired));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> promotionService.validateCoupon("SAVE20", List.of(new CreateOrderItemRequest(11L, 1))));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void rejectsOrdersBelowMinimumAmount() {
        Promotion minimum = new Promotion(
                "Minimum order promotion",
                "SAVE20",
                null,
                PromotionType.PERCENTAGE,
                new BigDecimal("20"),
                new BigDecimal("150.00"),
                LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(1),
                null);
        when(variantRepository.findActiveForCheckout(Set.of(11L))).thenReturn(List.of(eligibleVariant));
        when(promotionRepository.findByCodeForUpdate("SAVE20")).thenReturn(Optional.of(minimum));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> promotionService.validateCoupon("SAVE20", List.of(new CreateOrderItemRequest(11L, 1))));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void capsFixedDiscountAtWholeOrderSubtotal() {
        Promotion fixed = new Promotion(
                "Fixed amount promotion",
                "SAVE20",
                null,
                PromotionType.FIXED_AMOUNT,
                new BigDecimal("300.00"),
                BigDecimal.ZERO,
                LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(1),
                null);
        when(variantRepository.findActiveForCheckout(Set.of(11L, 22L)))
                .thenReturn(List.of(eligibleVariant, otherVariant));
        when(promotionRepository.findByCodeForUpdate("SAVE20")).thenReturn(Optional.of(fixed));

        var quote = promotionService.validateCoupon(
                "SAVE20",
                List.of(new CreateOrderItemRequest(11L, 1), new CreateOrderItemRequest(22L, 1)));

        assertEquals(new BigDecimal("300.00"), quote.orderSubtotal());
        assertEquals(new BigDecimal("300.00"), quote.discountAmount());
        assertEquals(new BigDecimal("0.00"), quote.totalAmount());
    }

    @Test
    void rejectsPromotionAfterItsUsageLimitIsReached() {
        ReflectionTestUtils.setField(promotion, "usedCount", 10);
        when(variantRepository.findActiveForCheckout(Set.of(11L))).thenReturn(List.of(eligibleVariant));
        when(promotionRepository.findByCodeForUpdate("SAVE20")).thenReturn(Optional.of(promotion));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> promotionService.validateCoupon("SAVE20", List.of(new CreateOrderItemRequest(11L, 1))));

        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void availablePromotionsExcludeExhaustedCodesAndReportRemainingUses() {
        promotion.recordUse();
        promotion.recordUse();
        Promotion exhausted = new Promotion(
                "Limited promotion",
                "LIMITED",
                null,
                PromotionType.FIXED_AMOUNT,
                new BigDecimal("50"),
                BigDecimal.ZERO,
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                1);
        exhausted.recordUse();
        LocalDate today = LocalDate.now();
        when(promotionRepository
                .findAllByActiveTrueAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByEndDateAsc(today, today))
                .thenReturn(List.of(promotion, exhausted));

        var result = promotionService.getAvailablePromotions();

        assertEquals(1, result.size());
        assertEquals("SAVE20", result.get(0).code());
        assertEquals(8, result.get(0).remainingUses());
    }

    @Test
    void deletesPromotionThatHasNotBeenUsed() {
        ReflectionTestUtils.setField(promotion, "id", 1L);
        when(promotionRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(promotion));
        when(storeOrderRepository.existsByPromotion_Id(1L)).thenReturn(false);

        promotionService.deletePromotion(1L);

        verify(promotionRepository).delete(promotion);
    }

    @Test
    void refusesToDeletePromotionReferencedByAnOrder() {
        ReflectionTestUtils.setField(promotion, "id", 1L);
        when(promotionRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(promotion));
        when(storeOrderRepository.existsByPromotion_Id(1L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> promotionService.deletePromotion(1L));

        assertEquals(409, exception.getStatusCode().value());
        verify(promotionRepository, never()).delete(promotion);
    }
}
