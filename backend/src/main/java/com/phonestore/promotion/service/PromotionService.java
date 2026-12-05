package com.phonestore.promotion.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.order.dto.CreateOrderItemRequest;
import com.phonestore.order.repository.StoreOrderRepository;
import com.phonestore.order.repository.ProductVariantOrderRepository;
import com.phonestore.promotion.dto.AdminPromotionResponse;
import com.phonestore.promotion.dto.CouponQuoteResponse;
import com.phonestore.promotion.dto.PromotionRequest;
import com.phonestore.promotion.dto.PublicPromotionResponse;
import com.phonestore.promotion.model.Promotion;
import com.phonestore.promotion.model.PromotionType;
import com.phonestore.promotion.repository.PromotionRepository;

@Service
public class PromotionService {

    private static final BigDecimal PERCENTAGE_MAX = new BigDecimal("100");

    private final PromotionRepository promotionRepository;
    private final ProductVariantOrderRepository variantRepository;
    private final StoreOrderRepository storeOrderRepository;

    public PromotionService(
            PromotionRepository promotionRepository,
            ProductVariantOrderRepository variantRepository,
            StoreOrderRepository storeOrderRepository) {
        this.promotionRepository = promotionRepository;
        this.variantRepository = variantRepository;
        this.storeOrderRepository = storeOrderRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminPromotionResponse> getPromotions() {
        return promotionRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicPromotionResponse> getAvailablePromotions() {
        LocalDate today = LocalDate.now();
        return promotionRepository.findAllByActiveTrueAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByEndDateAsc(
                        today, today).stream()
                .filter(promotion -> promotion.getMaxUses() == null
                        || promotion.getUsedCount() < promotion.getMaxUses())
                .map(promotion -> new PublicPromotionResponse(
                        promotion.getId(),
                        promotion.getName(),
                        promotion.getCode(),
                        promotion.getDescription(),
                        promotion.getDiscountType(),
                        promotion.getDiscountValue(),
                        promotion.getMinimumOrderAmount(),
                        promotion.getStartDate(),
                        promotion.getEndDate(),
                        promotion.getMaxUses() == null ? null : promotion.getMaxUses() - promotion.getUsedCount()))
                .toList();
    }

    @Transactional
    public AdminPromotionResponse createPromotion(PromotionRequest request) {
        validateRequest(request, null, 0);
        Promotion promotion = new Promotion(
                request.name().trim(),
                normalizeCode(request.code()),
                clean(request.description()),
                request.discountType(),
                request.discountValue(),
                request.minimumOrderAmount(),
                request.startDate(),
                request.endDate(),
                request.maxUses());
        return toResponse(promotionRepository.save(promotion));
    }

    @Transactional
    public AdminPromotionResponse updatePromotion(Long id, PromotionRequest request) {
        Promotion promotion = promotionRepository.findById(id)
                .orElseThrow(() -> notFound("Promotion not found"));
        validateRequest(request, id, promotion.getUsedCount());
        promotion.update(
                request.name().trim(),
                normalizeCode(request.code()),
                clean(request.description()),
                request.discountType(),
                request.discountValue(),
                request.minimumOrderAmount(),
                request.startDate(),
                request.endDate(),
                request.maxUses());
        return toResponse(promotion);
    }

    @Transactional
    public void deletePromotion(Long id) {
        Promotion promotion = promotionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> notFound("Promotion not found"));
        if (promotion.getUsedCount() > 0 || storeOrderRepository.existsByPromotion_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Promotion has been used in orders and cannot be deleted");
        }
        promotion.clearLegacyProductTargets();
        promotionRepository.delete(promotion);
    }

    @Transactional
    public AdminPromotionResponse setPromotionActive(Long id, boolean active) {
        Promotion promotion = promotionRepository.findById(id)
                .orElseThrow(() -> notFound("Promotion not found"));
        promotion.setActive(active);
        return toResponse(promotion);
    }

    @Transactional
    public CouponQuoteResponse validateCoupon(String code, List<CreateOrderItemRequest> items) {
        Map<Long, ProductVariant> variantsById = loadActiveVariants(items);
        BigDecimal subtotal = calculateSubtotal(items, variantsById);
        Promotion promotion = findPromotionForUse(code);
        return toQuote(promotion, items, variantsById, subtotal);
    }

    @Transactional
    public PromotionConsumption consumeCoupon(
            String code,
            List<CreateOrderItemRequest> items,
            Map<Long, ProductVariant> variantsById,
            BigDecimal subtotal) {
        Promotion promotion = findPromotionForUse(code);
        CouponQuoteResponse quote = toQuote(promotion, items, variantsById, subtotal);
        promotion.recordUse();
        return new PromotionConsumption(promotion, quote);
    }

    @Transactional
    public void releaseCouponUse(Long promotionId) {
        Promotion promotion = promotionRepository.findByIdForUpdate(promotionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Order promotion no longer exists"));
        promotion.releaseUse();
    }

    private CouponQuoteResponse toQuote(
            Promotion promotion,
            List<CreateOrderItemRequest> items,
            Map<Long, ProductVariant> variantsById,
            BigDecimal subtotal) {
        validateUsable(promotion, subtotal);
        for (CreateOrderItemRequest item : items) {
            if (!variantsById.containsKey(item.variantId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid product variant in order");
            }
        }

        BigDecimal discount = promotion.getDiscountType() == PromotionType.PERCENTAGE
                ? subtotal.multiply(promotion.getDiscountValue())
                        .divide(PERCENTAGE_MAX, 2, RoundingMode.HALF_UP)
                : promotion.getDiscountValue().min(subtotal).setScale(2, RoundingMode.HALF_UP);
        return new CouponQuoteResponse(
                promotion.getCode(),
                subtotal,
                discount,
                subtotal.subtract(discount).setScale(2, RoundingMode.HALF_UP));
    }

    private void validateUsable(Promotion promotion, BigDecimal subtotal) {
        LocalDate today = LocalDate.now();
        if (!promotion.isActive()
                || today.isBefore(promotion.getStartDate())
                || today.isAfter(promotion.getEndDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coupon is not currently valid");
        }
        if (promotion.getMaxUses() != null && promotion.getUsedCount() >= promotion.getMaxUses()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Coupon usage limit has been reached");
        }
        if (subtotal.compareTo(promotion.getMinimumOrderAmount()) < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Order does not meet the coupon minimum amount");
        }
    }

    private Promotion findPromotionForUse(String code) {
        return promotionRepository.findByCodeForUpdate(normalizeCode(code))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coupon not found"));
    }

    private Map<Long, ProductVariant> loadActiveVariants(List<CreateOrderItemRequest> items) {
        Set<Long> ids = uniqueVariantIds(items);
        List<ProductVariant> variants = variantRepository.findActiveForCheckout(ids);
        if (variants.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more product variants are unavailable");
        }
        return variants.stream().collect(Collectors.toMap(ProductVariant::getId, Function.identity()));
    }

    private BigDecimal calculateSubtotal(
            List<CreateOrderItemRequest> items, Map<Long, ProductVariant> variantsById) {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CreateOrderItemRequest item : items) {
            ProductVariant variant = variantsById.get(item.variantId());
            if (variant.getStock() < item.quantity()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Insufficient stock for variant " + variant.getSku());
            }
            subtotal = subtotal.add(variant.getPrice().multiply(BigDecimal.valueOf(item.quantity())));
        }
        return subtotal;
    }

    private void validateRequest(PromotionRequest request, Long currentId, int usedCount) {
        String normalizedCode = normalizeCode(request.code());
        boolean duplicateCode = currentId == null
                ? promotionRepository.existsByCodeIgnoreCase(normalizedCode)
                : promotionRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, currentId);
        if (duplicateCode) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Promotion code already exists");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw badRequest("Promotion end date must be on or after its start date");
        }
        if (request.discountType() == PromotionType.PERCENTAGE
                && request.discountValue().compareTo(PERCENTAGE_MAX) > 0) {
            throw badRequest("Percentage discount cannot exceed 100");
        }
        if (request.maxUses() != null && request.maxUses() < usedCount) {
            throw badRequest("Maximum uses cannot be less than the number of uses already recorded");
        }
    }

    private Set<Long> uniqueVariantIds(List<CreateOrderItemRequest> items) {
        Set<Long> ids = new HashSet<>();
        for (CreateOrderItemRequest item : items) {
            if (!ids.add(item.variantId())) {
                throw badRequest("Each product variant may only appear once per order");
            }
        }
        return ids;
    }

    private AdminPromotionResponse toResponse(Promotion promotion) {
        return new AdminPromotionResponse(
                promotion.getId(),
                promotion.getName(),
                promotion.getCode(),
                promotion.getDescription(),
                promotion.getDiscountType(),
                promotion.getDiscountValue(),
                promotion.getMinimumOrderAmount(),
                promotion.getStartDate(),
                promotion.getEndDate(),
                promotion.getMaxUses(),
                promotion.getUsedCount(),
                promotion.isActive());
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ResponseStatusException notFound(String detail) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, detail);
    }

    private ResponseStatusException badRequest(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
