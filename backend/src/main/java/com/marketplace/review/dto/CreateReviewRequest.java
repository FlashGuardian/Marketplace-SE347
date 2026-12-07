package com.marketplace.review.dto;

import java.math.BigDecimal;

/**
 * Body của POST /api/orders/{id}/reviews. rating để BigDecimal để phát hiện số lẻ như 4.5 (JSON sẽ không
 * tự cắt thành 4); việc kiểm tra 1 đến 5 và độ dài nhận xét làm ở service để trả đúng mã lỗi.
 */
public record CreateReviewRequest(BigDecimal rating, String comment) {
}
