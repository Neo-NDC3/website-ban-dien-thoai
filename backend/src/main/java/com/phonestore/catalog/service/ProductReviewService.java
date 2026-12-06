package com.phonestore.catalog.service;

import com.phonestore.catalog.dto.CreateProductReviewRequest;
import com.phonestore.catalog.dto.ProductReviewReplyRequest;
import com.phonestore.catalog.dto.ProductReviewReplyResponse;
import com.phonestore.catalog.dto.ProductReviewResponse;
import com.phonestore.catalog.dto.ProductReviewSummaryResponse;
import com.phonestore.catalog.dto.UpdateProductReviewRequest;

public interface ProductReviewService {

    ProductReviewSummaryResponse getReviews(Long productId);

    ProductReviewResponse createReview(Long productId, String userEmail, CreateProductReviewRequest request);

    ProductReviewResponse updateReview(
            Long productId,
            Long reviewId,
            String userEmail,
            UpdateProductReviewRequest request);

    void deleteReview(Long productId, Long reviewId, String userEmail);

    ProductReviewReplyResponse createReply(
            Long productId,
            Long reviewId,
            String userEmail,
            ProductReviewReplyRequest request);

    ProductReviewReplyResponse updateReply(
            Long productId,
            Long reviewId,
            Long replyId,
            String userEmail,
            ProductReviewReplyRequest request);

    void deleteReply(Long productId, Long reviewId, Long replyId, String userEmail);
}
