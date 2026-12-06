package com.phonestore.catalog.dto;

import java.time.Instant;
import java.util.List;

public record ProductReviewResponse(
        Long id,
        Long productId,
        Long userId,
        String authorName,
        int rating,
        String comment,
        Instant createdAt,
        Instant updatedAt,
        List<ProductReviewReplyResponse> replies) {
}
