package com.marketplace.product.admin.dto;

import java.time.LocalDateTime;

public record AdminProductItem(Long id, String name, long price, String status, Long sellerId,
        String sellerName, String categoryName, String thumbnailUrl, LocalDateTime createdAt, String violationReason) {}
