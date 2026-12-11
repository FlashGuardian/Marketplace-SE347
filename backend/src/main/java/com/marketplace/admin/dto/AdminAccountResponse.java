package com.marketplace.admin.dto;

import com.marketplace.auth.model.User;

public record AdminAccountResponse(
        Long id,
        String fullName,
        String email,
        User.Role role,
        User.Status status
) {
    public static AdminAccountResponse from(User user) {
        return new AdminAccountResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getStatus()
        );
    }
}
