package com.marketplace.auth.service;

public class PasswordReuseException extends RuntimeException {

    public PasswordReuseException() {
        super("New password must be different from the current password");
    }
}
