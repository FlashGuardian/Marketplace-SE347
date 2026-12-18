package com.marketplace.order.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderPartResponse(
        Long id,
        String orderCode,
        Long purchaseId,
        Long sellerId,
        String sellerName,
        Long buyerId,
        String buyerName,
        OrderStatus status,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        List<PurchaseResponse.Item> items
) {
}
