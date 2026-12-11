package com.marketplace.admin.service;

public class AdminAccountNotFoundException extends RuntimeException {

    public AdminAccountNotFoundException(Long userId) {
        super("Account " + userId + " was not found.");
    }
}
