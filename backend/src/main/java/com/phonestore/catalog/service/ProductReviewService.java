package com.phonestore.catalog.service;

import com.phonestore.catalog.dto.CreateProductReviewRequest;
import com.phonestore.catalog.dto.ProductReviewResponse;
import com.phonestore.catalog.dto.ProductReviewSummaryResponse;

public interface ProductReviewService {

    ProductReviewSummaryResponse getReviews(Long productId);

    ProductReviewResponse createReview(Long productId, String userEmail, CreateProductReviewRequest request);

    void deleteReview(Long productId, Long reviewId, String userEmail);
}
