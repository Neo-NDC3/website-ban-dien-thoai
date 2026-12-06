package com.phonestore.support.dto;

import java.time.Instant;

public record SupportThreadResponse(
        Long customerId,
        String customerName,
        String customerEmail,
        long unreadCount,
        String lastMessage,
        Instant lastMessageAt) {
}
