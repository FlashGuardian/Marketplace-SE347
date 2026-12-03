package com.marketplace.product.dto;

import java.time.LocalDateTime;

/** Một dòng trong "Sản phẩm của tôi" (UC08). Các cờ can* do backend tính để frontend chỉ việc hiển thị. */
public record MyProductItem(
        Long id,
        String name,
        long price,
        String status,
        String hiddenBy,
        String violationReason,
        String conditionLevel,
        String categoryName,
        String thumbnailUrl,
        LocalDateTime createdAt,
        LocalDateTime editedAt,
        boolean hasActiveOrder,
        boolean canEdit,
        boolean canHide,
        boolean canShow
) {
}
