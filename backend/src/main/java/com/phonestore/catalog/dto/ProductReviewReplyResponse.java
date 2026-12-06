package com.phonestore.catalog.dto;

import java.time.Instant;

public record ProductReviewReplyResponse(
        Long id,
        Long reviewId,
        Long userId,
        String authorName,
        String authorRole,
        String comment,
        Instant createdAt,
        Instant updatedAt) {
}
