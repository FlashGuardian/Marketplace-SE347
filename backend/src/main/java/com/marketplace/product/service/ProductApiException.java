package com.marketplace.product.service;

import org.springframework.http.HttpStatus;

/** Lỗi nghiệp vụ của UC05/UC06, trả về dạng {code, message}. */
public class ProductApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ProductApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
