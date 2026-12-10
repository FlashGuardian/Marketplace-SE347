package com.marketplace.common.upload;

public class InvalidImageFileException extends RuntimeException {

    private final String code;

    public InvalidImageFileException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
