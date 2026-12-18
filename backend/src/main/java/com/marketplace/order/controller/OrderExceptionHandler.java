package com.marketplace.order.controller;

import com.marketplace.order.service.PurchaseException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice(basePackageClasses = PurchaseController.class)
public class OrderExceptionHandler {

    @ExceptionHandler(PurchaseException.class)
    public ResponseEntity<Map<String, Object>> handlePurchase(PurchaseException exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", exception.getCode());
        body.put("message", exception.getMessage());
        if (!exception.getProductIds().isEmpty()) {
            body.put("productIds", exception.getProductIds());
        }
        return ResponseEntity.status(exception.getStatus()).body(body);
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            MissingRequestHeaderException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<Map<String, String>> handleInvalidRequest() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("code", "VALIDATION_ERROR", "message", "Dữ liệu yêu cầu không hợp lệ"));
    }
}
