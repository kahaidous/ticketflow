package com.ticketflow.notificationservice.entities;

import java.util.Optional;

/**
 * Kinds of notification. The Angular client translates and styles a notification from its type; the
 * {@code title} and {@code message} sent by the API are only a readable default (English).
 */
public enum NotificationType {

    PAYMENT_SUCCEEDED("PaymentSucceeded"),
    PAYMENT_FAILED("PaymentFailed"),
    BOOKING_CANCELLED("BookingCancelled");

    private final String eventType;

    NotificationType(String eventType) {
        this.eventType = eventType;
    }

    /**
     * The notification type of an event, from the {@code eventType} field of the message. Empty for an event
     * this service does not know: it is IGNORED, so that a producer can add new event types without breaking
     * the consumers that do not care about them.
     */
    public static Optional<NotificationType> fromEventType(String eventType) {
        for (NotificationType type : values()) {
            if (type.eventType.equals(eventType)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
