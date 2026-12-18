package com.marketplace.order.dto;

import com.marketplace.order.model.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record MyOrderResponse(
        Long orderId,
        String orderCode,
        OrderStatus status,
        String statusLabel,
        BigDecimal totalAmount,
        LocalDateTime expiresAt,
        LocalDateTime completedAt,
        String rejectReason,
        String cancelReason,
        List<OrderItemResponse> items
) {
}
