package com.ticketflow.notificationservice.dto;

import com.ticketflow.notificationservice.entities.Notification;
import com.ticketflow.notificationservice.entities.NotificationType;
import java.time.Instant;

/** What the Angular client receives (REST and SSE). */
public record NotificationResponse(
        Long id,
        NotificationType type,
        Long customerId,
        Long bookingId,
        String title,
        String message,
        boolean read,
        Instant createdAt,
        Instant readAt) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getCustomerId(), n.getBookingId(),
                n.getTitle(), n.getMessage(), n.isRead(), n.getCreatedAt(), n.getReadAt());
    }
}
