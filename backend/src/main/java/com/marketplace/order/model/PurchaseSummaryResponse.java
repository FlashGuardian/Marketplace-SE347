package com.marketplace.order.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PurchaseSummaryResponse(
        Long id,
        String purchaseCode,
        LocalDateTime createdAt,
        BigDecimal totalAmount,
        int partCount,
        List<OrderStatus> partStatuses
) {
}
