package com.marketplace.notification.model;

/** Loại thông báo (tài liệu enum 2.14). Cột notifications.type là VARCHAR, code dùng enum này để khỏi sai chính tả. */
public enum NotificationType {
    ORDER_CREATED("Có đơn hàng mới"),
    ORDER_CONFIRMED("Đơn được xác nhận"),
    ORDER_REJECTED("Đơn bị từ chối"),
    ORDER_SHIPPING("Đơn đang giao nhận"),
    ORDER_COMPLETED("Đơn hoàn thành"),
    ORDER_CANCELLED("Đơn bị hủy"),
    NEW_MESSAGE("Tin nhắn mới"),
    PRODUCT_HIDDEN("Sản phẩm bị ẩn"),
    PRODUCT_REMOVED("Sản phẩm bị gỡ"),
    ACCOUNT_LOCKED("Tài khoản bị khóa"),
    ACCOUNT_UNLOCKED("Tài khoản được mở khóa"),
    REPORT_RESOLVED("Báo cáo đã xử lý");

    private final String label;

    NotificationType(String label) {
        this.label = label;
    }

    /** Nhãn hiển thị, dùng làm tiêu đề mặc định của thông báo. */
    public String label() {
        return label;
    }
}
