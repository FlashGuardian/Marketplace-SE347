package com.marketplace.admin.dto;

import com.marketplace.auth.model.User;

public record AdminAccountDetailsResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String avatarUrl,
        User.Role role,
        User.Status status,
        String lockReason,
        long buyingOrderCount,
        long sellingOrderCount,
        long productCount,
        long reportCount
) {
}
