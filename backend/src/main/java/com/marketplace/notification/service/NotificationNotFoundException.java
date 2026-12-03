package com.marketplace.notification.service;

public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException() {
        super("Không tìm thấy thông báo.");
    }
}
