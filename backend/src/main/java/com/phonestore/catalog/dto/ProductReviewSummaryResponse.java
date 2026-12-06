package com.phonestore.catalog.dto;

import java.util.List;
import java.util.Map;

public record ProductReviewSummaryResponse(
        double averageRating,
        long totalReviews,
        Map<Integer, Long> ratingCounts,
        List<ProductReviewResponse> reviews) {
}
