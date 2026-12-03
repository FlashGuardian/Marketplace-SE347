package com.marketplace.notification.dto;

import java.util.List;

/** Khuôn phân trang chung của tài liệu API: {items, page, size, totalItems, totalPages}; page bắt đầu từ 1. */
public record NotificationPage(
        List<NotificationResponse> items, int page, int size, long totalItems, int totalPages
) {
}
