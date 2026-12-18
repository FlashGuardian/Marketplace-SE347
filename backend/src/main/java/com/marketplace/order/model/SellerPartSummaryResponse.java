package com.marketplace.order.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SellerPartSummaryResponse(
        Long id,
        String orderCode,
        String buyerName,
        OrderStatus status,
        LocalDateTime createdAt,
        BigDecimal totalAmount,
        List<PurchaseResponse.Item> items
) {
}
