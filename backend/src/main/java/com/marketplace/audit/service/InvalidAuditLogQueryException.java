package com.marketplace.audit.service;

public class InvalidAuditLogQueryException extends RuntimeException {

    public InvalidAuditLogQueryException(String message) {
        super(message);
    }
}
