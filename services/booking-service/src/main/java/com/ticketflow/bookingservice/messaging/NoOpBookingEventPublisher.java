package com.ticketflow.bookingservice.messaging;

import com.ticketflow.bookingservice.entities.Booking;

/** Publishes nothing. Used when {@code ticketflow.kafka.publish-enabled=false} (tests, or a run without Kafka). */
public class NoOpBookingEventPublisher implements BookingEventPublisher {

    @Override
    public void paymentSucceeded(Booking booking) {
    }

    @Override
    public void paymentFailed(Booking booking, String reason) {
    }

    @Override
    public void bookingCancelled(Booking booking, boolean refunded) {
    }
}
