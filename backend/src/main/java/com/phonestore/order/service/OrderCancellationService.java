package com.phonestore.order.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.catalog.model.ProductVariant;
import com.phonestore.catalog.repository.ProductVariantRepository;
import com.phonestore.order.model.OrderStatus;
import com.phonestore.order.model.StoreOrder;
import com.phonestore.promotion.service.PromotionService;

@Service
public class OrderCancellationService {

    private final ProductVariantRepository variantRepository;
    private final PromotionService promotionService;

    public OrderCancellationService(
            ProductVariantRepository variantRepository,
            PromotionService promotionService) {
        this.variantRepository = variantRepository;
        this.promotionService = promotionService;
    }

    @Transactional
    public void cancel(StoreOrder order) {
        OrderStatus currentStatus = order.getStatus();
        if (!order.changeStatus(OrderStatus.CANCELLED)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Order status cannot change from " + currentStatus + " to CANCELLED");
        }

        List<Long> variantIds = order.getItems().stream()
                .map(item -> item.getVariant().getId())
                .distinct()
                .toList();
        Map<Long, ProductVariant> lockedVariants = new HashMap<>();
        variantRepository.findAllForUpdate(variantIds)
                .forEach(variant -> lockedVariants.put(variant.getId(), variant));
        if (lockedVariants.size() != variantIds.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Unable to restore order inventory");
        }
        order.getItems().forEach(item ->
                lockedVariants.get(item.getVariant().getId()).increaseStock(item.getQuantity()));

        if (order.getPromotion() != null) {
            promotionService.releaseCouponUse(order.getPromotion().getId());
        }
    }
}
