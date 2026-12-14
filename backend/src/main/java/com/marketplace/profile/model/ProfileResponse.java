package com.marketplace.profile.model;

public record ProfileResponse(
        Long userId,
        String fullName,
        String email,
        String phone,
        String avatarUrl
) {
}
