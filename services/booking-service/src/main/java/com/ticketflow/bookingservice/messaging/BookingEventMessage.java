package com.ticketflow.bookingservice.messaging;

import java.math.BigDecimal;

/**
 * The JSON sent to Kafka (the CONTRACT with the consumers). It is an envelope (what happened, when, which
 * version of the format) around the data of the booking.
 * <p>
 * Compatible changes (a new optional field) keep {@code version} at 1: consumers ignore what they do not know.
 * A breaking change publishes {@code version} 2.
 *
 * @param eventId    unique and DETERMINISTIC ({@code booking-<id>-<type>}): publishing the same fact twice
 *                   produces the same id, so a consumer can drop the duplicate
 * @param eventType  {@code PaymentSucceeded}, {@code PaymentFailed} or {@code BookingCancelled}
 * @param version    version of this format
 * @param occurredAt ISO-8601 instant, as text
 */
public record BookingEventMessage(String eventId, String eventType, int version, String occurredAt, Data data) {


    public record Data(Long bookingId,
                       Long customerId,
                       BigDecimal amount,
                       Long paymentId,
                       String eventTitle,
                       String reason,
                       Boolean refunded,
                       // Keycloak id of the customer: the notifications are shown to this user only (optional field, format stays v1)
                       String customerSub) {
    }
}
