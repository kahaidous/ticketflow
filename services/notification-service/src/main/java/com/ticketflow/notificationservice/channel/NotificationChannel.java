package com.ticketflow.notificationservice.channel;

import com.ticketflow.notificationservice.entities.Notification;

/**
 * A way to reach the customer (email, SMS, push...). Port/adapter, like PaymentProvider in payment-service:
 * the service depends on this interface, never on a mail library. Today the only channel is simulated;
 * a real one is a new bean implementing this interface, nothing else changes.
 * <p>
 * The in-app channel (the Angular notification centre) is not a NotificationChannel: it is the notification
 * row itself, read through the REST API and pushed live through the SSE stream.
 */
public interface NotificationChannel {

    /** Sends the notification. A failure must not propagate: the notification is already saved. */
    void deliver(Notification notification);
}
