package com.marketplace.review.dto;

import java.time.LocalDateTime;

/** Một đánh giá mà người dùng nhận được (UC16.3). */
public record ReviewItem(int rating, String comment, Reviewer reviewer, LocalDateTime createdAt) {

    public record Reviewer(Long id, String fullName) {
    }
}
