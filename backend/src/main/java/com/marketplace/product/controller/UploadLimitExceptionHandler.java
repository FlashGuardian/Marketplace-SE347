package com.marketplace.product.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

/**
 * File hoặc cả request vượt giới hạn multipart (spring.servlet.multipart.*). Lỗi này phát sinh khi đọc request,
 * trước khi chọn controller, nên handler không thể giới hạn theo controller.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UploadLimitExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> tooLarge(MaxUploadSizeExceededException e) {
        return ProductExceptionHandler.body(HttpStatus.BAD_REQUEST, "IMAGE_TOO_LARGE",
                "Mỗi ảnh tối đa 5 MB và tổng dung lượng không quá 30 MB.");
    }
}
