package com.marketplace.product.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Chi tiết sản phẩm công khai (UC05). Không chứa email hay số điện thoại người bán. */
public record ProductDetailResponse(
        Long id,
        String name,
        String description,
        long price,
        String conditionLevel,
        String pickupLocation,
        String status,
        LocalDateTime createdAt,
        Category category,
        Seller seller,
        List<Image> images
) {
    public record Category(Integer id, String name) {
    }

    public record Seller(Long id, String fullName) {
    }

    public record Image(Long id, String url, int sortOrder, boolean thumbnail) {
    }
}
