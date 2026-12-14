package com.marketplace.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.marketplace.notification.model.Notification;

import java.time.LocalDateTime;

/** Một thông báo trong danh sách (NT.1). */
public record NotificationResponse(
        Long id,
        String type,
        String title,
        String content,
        String refType,
        Long refId,
        @JsonProperty("isRead") boolean isRead,
        LocalDateTime createdAt
) {

    public static NotificationResponse of(Notification n) {
        return new NotificationResponse(
                n.getId(), n.getType(), n.getTitle(), n.getContent(),
                n.getRefType() == null ? null : n.getRefType().name(),
                n.getRefId(), n.isRead(), n.getCreatedAt());
    }
}
