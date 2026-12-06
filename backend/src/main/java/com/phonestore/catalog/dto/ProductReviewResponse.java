package com.phonestore.catalog.dto;

import java.time.Instant;

public record ProductReviewResponse(
        Long id,
        Long productId,
        Long userId,
        String authorName,
        int rating,
        String comment,
        Instant createdAt) {
}
