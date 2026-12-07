package com.phonestore.support.dto;

import java.time.Instant;

public record SupportMessageResponse(
        Long id,
        Long customerId,
        Long senderId,
        String senderName,
        String senderRole,
        String content,
        String imageUrl,
        Instant createdAt) {
}
