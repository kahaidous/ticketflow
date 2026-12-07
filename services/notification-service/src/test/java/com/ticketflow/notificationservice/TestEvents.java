package com.ticketflow.notificationservice;

import com.ticketflow.notificationservice.events.BookingEvent;
import java.math.BigDecimal;
import java.time.Instant;

/** Builds events for the tests, in Java and in JSON. */
public final class TestEvents {

    private TestEvents() {
    }

    public static BookingEvent event(String eventId, String eventType, Long customerId, Long bookingId) {
        return new BookingEvent(eventId, eventType, 1, Instant.parse("2026-11-09T10:15:30Z"),
                new BookingEvent.Data(bookingId, customerId, new BigDecimal("300.00"), 17L, "Concert", null, null));
    }

    /** The same event as the JSON that booking-service publishes. */
    public static String json(String eventId, String eventType, long customerId, long bookingId) {
        return """
                {"eventId":"%s","eventType":"%s","version":1,"occurredAt":"2026-11-09T10:15:30Z",
                 "data":{"bookingId":%d,"customerId":%d,"amount":300.00,"paymentId":17,"eventTitle":"Concert"}}"""
                .formatted(eventId, eventType, bookingId, customerId);
    }
}
