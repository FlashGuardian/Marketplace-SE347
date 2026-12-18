package com.marketplace.order.model;

import com.marketplace.order.model.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PurchaseResponse(
        Long id,
        String purchaseCode,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        List<Part> parts
) {

    public record Part(
            Long id,
            String orderCode,
            Long sellerId,
            String sellerName,
            OrderStatus status,
            BigDecimal totalAmount,
            List<Item> items
    ) {
    }

    public record Item(Long productId, String productName, BigDecimal unitPrice) {
    }
}
