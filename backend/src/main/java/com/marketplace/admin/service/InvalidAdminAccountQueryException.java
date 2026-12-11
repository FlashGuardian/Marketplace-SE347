package com.marketplace.admin.service;

public class InvalidAdminAccountQueryException extends RuntimeException {

    public InvalidAdminAccountQueryException() {
        super("Tham số phân trang không hợp lệ: page từ 1 trở lên, size từ 1 đến 50.");
    }
}
