package com.marketplace.review.dto;

import java.time.LocalDateTime;

/** Đánh giá mình đã gửi cho một đơn (UC16.2). */
public record MyReview(int rating, String comment, LocalDateTime createdAt) {
}
