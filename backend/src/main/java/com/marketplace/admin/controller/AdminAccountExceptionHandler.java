package com.marketplace.admin.controller;

import com.marketplace.admin.service.AdminAccountNotFoundException;
import com.marketplace.admin.service.AdminAccountLockNotAllowedException;
import com.marketplace.admin.service.InvalidAdminAccountQueryException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

@RestControllerAdvice(assignableTypes = AdminAccountController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AdminAccountExceptionHandler {

    @ExceptionHandler(InvalidAdminAccountQueryException.class)
    public ResponseEntity<Map<String, String>> invalidPagination(InvalidAdminAccountQueryException exception) {
        return error("INVALID_PAGINATION", exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> invalidParameter(MethodArgumentTypeMismatchException exception) {
        return error("INVALID_REQUEST", "Tham số " + exception.getName() + " không hợp lệ.");
    }

    @ExceptionHandler(AdminAccountNotFoundException.class)
    public ResponseEntity<Map<String, String>> accountNotFound(AdminAccountNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("code", "ACCOUNT_NOT_FOUND", "message", exception.getMessage()));
    }

    @ExceptionHandler(AdminAccountLockNotAllowedException.class)
    public ResponseEntity<Map<String, String>> accountLockNotAllowed(AdminAccountLockNotAllowedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("code", "ACCOUNT_LOCK_NOT_ALLOWED", "message", exception.getMessage()));
    }

    private static ResponseEntity<Map<String, String>> error(String code, String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("code", code, "message", message));
    }
}
