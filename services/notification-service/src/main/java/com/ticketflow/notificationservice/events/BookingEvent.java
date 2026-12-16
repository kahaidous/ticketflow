package com.ticketflow.notificationservice.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * The JSON message that booking-service publishes on Kafka. This is a CONTRACT between two services:
 * adding an optional field is compatible; renaming or removing one breaks the consumers.
 * <pre>
 * {
 *   "eventId": "7c1f...",            unique id of the event (the deduplication key)
 *   "eventType": "PaymentSucceeded", PaymentSucceeded | PaymentFailed | BookingCancelled
 *   "version": 1,                    version of the format
 *   "occurredAt": "2026-11-09T10:15:30Z",
 *   "data": { "bookingId": 42, "customerId": 2, "amount": 300.00, "paymentId": 17, "eventTitle": "Concert" }
 * }
 * </pre>
 * Unknown fields are ignored: a newer producer must not break this older consumer.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BookingEvent(String eventId, String eventType, Integer version, Instant occurredAt, Data data) {

    /**
     * The business content. Only {@code bookingId} and {@code customerId} are mandatory; the rest depends on the
     * event (amount and paymentId for a payment, reason for a failure, refunded for a cancellation).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(Long bookingId, Long customerId, BigDecimal amount, Long paymentId,
                       String eventTitle, String reason, Boolean refunded,
                       String customerSub) { // customerSub: Keycloak id of the customer (optional, added in step-12)
    }
}
