package com.marketplace.review.dto;

import java.util.List;

/** Danh sách đánh giá của một người kèm điểm trung bình và tổng số; page bắt đầu từ 1. */
public record UserReviewsPage(
        List<ReviewItem> items,
        double ratingAvg,
        long ratingCount,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
