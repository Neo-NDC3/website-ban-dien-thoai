package com.phonestore.promotion.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.admin.dto.ActiveRequest;
import com.phonestore.promotion.dto.AdminPromotionResponse;
import com.phonestore.promotion.dto.CouponQuoteResponse;
import com.phonestore.promotion.dto.CouponValidationRequest;
import com.phonestore.promotion.dto.PromotionRequest;
import com.phonestore.promotion.dto.PublicPromotionResponse;
import com.phonestore.promotion.service.PromotionService;

import jakarta.validation.Valid;

@Validated
@RestController
public class PromotionController {

    private final PromotionService promotionService;

    public PromotionController(PromotionService promotionService) {
        this.promotionService = promotionService;
    }

    @GetMapping("/api/admin/promotions")
    public List<AdminPromotionResponse> getPromotions() {
        return promotionService.getPromotions();
    }

    @GetMapping("/api/promotions/available")
    public List<PublicPromotionResponse> getAvailablePromotions() {
        return promotionService.getAvailablePromotions();
    }

    @PostMapping("/api/admin/promotions")
    public ResponseEntity<AdminPromotionResponse> createPromotion(
            @Valid @RequestBody PromotionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(promotionService.createPromotion(request));
    }

    @PutMapping("/api/admin/promotions/{id}")
    public AdminPromotionResponse updatePromotion(
            @PathVariable Long id,
            @Valid @RequestBody PromotionRequest request) {
        return promotionService.updatePromotion(id, request);
    }

    @DeleteMapping("/api/admin/promotions/{id}")
    public ResponseEntity<Void> deletePromotion(@PathVariable Long id) {
        promotionService.deletePromotion(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/api/admin/promotions/{id}/active")
    public AdminPromotionResponse setPromotionActive(
            @PathVariable Long id,
            @Valid @RequestBody ActiveRequest request) {
        return promotionService.setPromotionActive(id, request.active());
    }

    @PostMapping("/api/promotions/validate")
    public CouponQuoteResponse validateCoupon(@Valid @RequestBody CouponValidationRequest request) {
        return promotionService.validateCoupon(request.code(), request.items());
    }
}
