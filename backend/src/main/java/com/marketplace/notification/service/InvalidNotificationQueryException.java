package com.marketplace.notification.service;

public class InvalidNotificationQueryException extends RuntimeException {

    public InvalidNotificationQueryException() {
        super("Tham số phân trang không hợp lệ: page từ 1 trở lên, size từ 1 đến 50.");
    }
}
