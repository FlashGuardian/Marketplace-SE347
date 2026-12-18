package com.marketplace.chat.service;

import org.springframework.http.HttpStatus;

/** Lỗi nghiệp vụ của chat; code và message trả về theo định dạng {code, message}. */
public class ChatException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ChatException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
