package com.marketplace.product.dto;

import java.util.List;

/** Kết quả đăng bán (UC06): sản phẩm mới luôn ở trạng thái SELLING. */
public record CreatedProductResponse(Long id, String status, List<String> imageUrls) {
}
