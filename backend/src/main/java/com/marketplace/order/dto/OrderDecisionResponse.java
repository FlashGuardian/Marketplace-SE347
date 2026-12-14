package com.marketplace.order.dto;

import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.model.OrderStatusHistory;

import java.time.LocalDateTime;

public record OrderDecisionResponse(
        Long orderId,
        OrderStatus status,
        String rejectReason,
        String cancelReason,
        LocalDateTime changedAt
) {

    public static OrderDecisionResponse from(OrderStatusHistory history) {
        boolean rejected = history.getToStatus() == OrderStatus.REJECTED;
        boolean cancelled = history.getToStatus() == OrderStatus.CANCELLED;
        return new OrderDecisionResponse(
                history.getOrderId(),
                history.getToStatus(),
                rejected ? history.getReason() : null,
                cancelled ? history.getReason() : null,
                history.getCreatedAt()
        );
    }
}
