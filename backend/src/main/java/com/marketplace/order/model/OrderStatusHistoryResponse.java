package com.marketplace.order.model;

import java.time.LocalDateTime;

public record OrderStatusHistoryResponse(
        OrderStatus fromStatus,
        OrderStatus toStatus,
        Long changedBy,
        String reason,
        LocalDateTime createdAt
) {
}
