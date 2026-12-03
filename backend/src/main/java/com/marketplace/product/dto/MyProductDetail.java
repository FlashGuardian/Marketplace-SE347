package com.marketplace.product.dto;

import java.util.List;

/** Dữ liệu để người bán mở form chỉnh sửa (UC07). coreLocked = true khi áp dụng BR-08. */
public record MyProductDetail(
        Long id,
        String name,
        String description,
        long price,
        String conditionLevel,
        String pickupLocation,
        String status,
        String hiddenBy,
        String violationReason,
        boolean coreLocked,
        ProductDetailResponse.Category category,
        List<ProductDetailResponse.Image> images
) {
}
