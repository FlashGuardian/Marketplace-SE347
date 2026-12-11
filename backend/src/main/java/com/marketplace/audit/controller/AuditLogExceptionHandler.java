package com.marketplace.audit.controller;

import com.marketplace.audit.service.InvalidAuditLogQueryException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

@RestControllerAdvice(assignableTypes = AuditLogController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuditLogExceptionHandler {

    @ExceptionHandler(InvalidAuditLogQueryException.class)
    public ResponseEntity<Map<String, String>> invalidQuery(InvalidAuditLogQueryException exception) {
        return error(exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> invalidParameter(MethodArgumentTypeMismatchException exception) {
        return error("Tham số " + exception.getName() + " không hợp lệ.");
    }

    private static ResponseEntity<Map<String, String>> error(String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("code", "INVALID_AUDIT_LOG_QUERY", "message", message));
    }
}
