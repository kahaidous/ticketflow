package com.ticketflow.notificationservice.channel;

import com.ticketflow.notificationservice.entities.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Pretends to send an email: it only writes a log line. No SMTP server, no credentials, nothing leaves the
 * machine. Look for "[EMAIL simulated]" in the console after publishing an event.
 */
@Component
public class SimulatedEmailChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(SimulatedEmailChannel.class);

    @Override
    public void deliver(Notification n) {
        log.info("[EMAIL simulated] to customer {} | {} | {}", n.getCustomerId(), n.getTitle(), n.getMessage());
    }
}
