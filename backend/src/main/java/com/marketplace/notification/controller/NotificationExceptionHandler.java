package com.marketplace.notification.controller;

import com.marketplace.notification.service.InvalidNotificationQueryException;
import com.marketplace.notification.service.NotificationNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Lỗi của API thông báo theo định dạng tài liệu {code, message}; chỉ áp dụng cho NotificationController. */
@RestControllerAdvice(assignableTypes = NotificationController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class NotificationExceptionHandler {

    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound(NotificationNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(InvalidNotificationQueryException.class)
    public ResponseEntity<Map<String, Object>> invalidPagination(InvalidNotificationQueryException e) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_PAGINATION", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> invalidParameter(MethodArgumentTypeMismatchException e) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Tham số " + e.getName() + " không hợp lệ.");
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus status, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", code);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
