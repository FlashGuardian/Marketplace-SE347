package com.marketplace.order.dto;

import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.model.OrderStatusHistory;

import java.time.LocalDateTime;

public record OrderDecisionResponse(
        Long orderId,
        OrderStatus status,
        String rejectReason,
        LocalDateTime changedAt
) {

    public static OrderDecisionResponse from(OrderStatusHistory history) {
        return new OrderDecisionResponse(
                history.getOrderId(),
                history.getToStatus(),
                history.getReason(),
                history.getCreatedAt()
        );
    }
}
