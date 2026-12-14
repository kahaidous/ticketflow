package com.ticketflow.bookingservice.messaging;

import com.ticketflow.bookingservice.entities.Booking;

/**
 * Tells the rest of the system what happened to a booking. Other services (today notification-service)
 * react to these facts without booking-service knowing who they are.
 * <p>
 * Contract: publishing NEVER fails the caller. The booking is already saved when an event is published, so a
 * broker problem must not turn a successful booking operation into an error. Known limit: if the broker is down
 * at that moment the event is lost. The Outbox pattern (step-15-saga) removes this limit.
 */
public interface BookingEventPublisher {

    /** The booking was paid (or is free) and is now CONFIRMED. */
    void paymentSucceeded(Booking booking);

    /** The payment did not go through and the booking was CANCELLED. {@code reason} says why. */
    void paymentFailed(Booking booking, String reason);

    /** The booking was CANCELLED on request. {@code refunded} is true when a payment was given back. */
    void bookingCancelled(Booking booking, boolean refunded);
}
