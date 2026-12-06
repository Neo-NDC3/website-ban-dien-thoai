package com.phonestore.catalog.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.phonestore.catalog.dto.CreateProductReviewRequest;
import com.phonestore.catalog.dto.ProductReviewReplyRequest;
import com.phonestore.catalog.dto.ProductReviewReplyResponse;
import com.phonestore.catalog.dto.ProductReviewResponse;
import com.phonestore.catalog.dto.ProductReviewSummaryResponse;
import com.phonestore.catalog.dto.UpdateProductReviewRequest;
import com.phonestore.catalog.service.ProductReviewService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/products/{productId}/reviews")
public class ProductReviewController {

    private final ProductReviewService productReviewService;

    public ProductReviewController(ProductReviewService productReviewService) {
        this.productReviewService = productReviewService;
    }

    @GetMapping
    public ProductReviewSummaryResponse getReviews(@PathVariable @Min(1) Long productId) {
        return productReviewService.getReviews(productId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductReviewResponse createReview(
            @PathVariable @Min(1) Long productId,
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody CreateProductReviewRequest request) {
        return productReviewService.createReview(productId, user.getUsername(), request);
    }

    @PutMapping("/{reviewId}")
    public ProductReviewResponse updateReview(
            @PathVariable @Min(1) Long productId,
            @PathVariable @Min(1) Long reviewId,
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody UpdateProductReviewRequest request) {
        return productReviewService.updateReview(productId, reviewId, user.getUsername(), request);
    }

    @DeleteMapping("/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReview(
            @PathVariable @Min(1) Long productId,
            @PathVariable @Min(1) Long reviewId,
            @AuthenticationPrincipal UserDetails user) {
        productReviewService.deleteReview(productId, reviewId, user.getUsername());
    }

    @PostMapping("/{reviewId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductReviewReplyResponse createReply(
            @PathVariable @Min(1) Long productId,
            @PathVariable @Min(1) Long reviewId,
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody ProductReviewReplyRequest request) {
        return productReviewService.createReply(productId, reviewId, user.getUsername(), request);
    }

    @PutMapping("/{reviewId}/replies/{replyId}")
    public ProductReviewReplyResponse updateReply(
            @PathVariable @Min(1) Long productId,
            @PathVariable @Min(1) Long reviewId,
            @PathVariable @Min(1) Long replyId,
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody ProductReviewReplyRequest request) {
        return productReviewService.updateReply(productId, reviewId, replyId, user.getUsername(), request);
    }

    @DeleteMapping("/{reviewId}/replies/{replyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReply(
            @PathVariable @Min(1) Long productId,
            @PathVariable @Min(1) Long reviewId,
            @PathVariable @Min(1) Long replyId,
            @AuthenticationPrincipal UserDetails user) {
        productReviewService.deleteReply(productId, reviewId, replyId, user.getUsername());
    }
}
