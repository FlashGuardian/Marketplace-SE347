package com.marketplace.admin.service;

public class AdminAccountLockNotAllowedException extends RuntimeException {

    public AdminAccountLockNotAllowedException() {
        super("You cannot lock your own account or another administrator account.");
    }
}
