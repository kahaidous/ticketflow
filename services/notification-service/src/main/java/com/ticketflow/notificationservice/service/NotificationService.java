package com.ticketflow.notificationservice.service;

import com.ticketflow.notificationservice.channel.NotificationChannel;
import com.ticketflow.notificationservice.entities.Notification;
import com.ticketflow.notificationservice.entities.NotificationType;
import com.ticketflow.notificationservice.events.BookingEvent;
import com.ticketflow.notificationservice.exceptions.InvalidEventException;
import com.ticketflow.notificationservice.exceptions.ResourceNotFoundException;
import com.ticketflow.notificationservice.repos.NotificationRepo;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The business of the service: turn an event into a notification, once, and let the customer read them.
 * The database transaction only covers the local write; delivering (email, live push) happens after it.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepo notifications;
    private final List<NotificationChannel> channels; // Spring injects every NotificationChannel bean
    private final NotificationStream stream;
    private final TransactionTemplate tx;
    private final Clock clock;

    public NotificationService(NotificationRepo notifications, List<NotificationChannel> channels,
                               NotificationStream stream, TransactionTemplate tx, Clock clock) {
        this.notifications = notifications;
        this.channels = channels;
        this.stream = stream;
        this.tx = tx;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ from Kafka

    /**
     * Handles one event received from Kafka. IDEMPOTENT: Kafka may deliver the same event several times
     * (consumer restart, rebalance, redelivery after a crash). The same {@code eventId} produces ONE
     * notification, whatever the number of deliveries.
     *
     * @return the notification created, or empty if the event was ignored (unknown type) or already handled
     * @throws InvalidEventException if the event is incomplete: permanent error, the message goes to the DLT
     */
    public Optional<Notification> handle(BookingEvent event) {
        if (event == null || isBlank(event.eventId()) || isBlank(event.eventType())) {
            throw new InvalidEventException("The event has no eventId or no eventType");
        }
        Optional<NotificationType> type = NotificationType.fromEventType(event.eventType());
        if (type.isEmpty()) {
            // Not an error: another team may publish new event types on the same topic
            log.info("Ignoring event {} of unknown type {}", event.eventId(), event.eventType());
            return Optional.empty();
        }
        BookingEvent.Data data = event.data();
        if (data == null || data.bookingId() == null || data.customerId() == null) {
            throw new InvalidEventException("Event " + event.eventId() + " has no bookingId or customerId");
        }

        // 1st guard against replays: a cheap read
        if (notifications.existsByEventId(event.eventId())) {
            log.info("Event {} already handled, ignoring the duplicate", event.eventId());
            return Optional.empty();
        }
        Notification notification = compose(type.get(), event.eventId(), data);
        Notification saved;
        try {
            saved = tx.execute(status -> notifications.save(notification));
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            // 2nd guard: two consumers handled the same event at the same moment, the UNIQUE constraint on
            // event_id refused the second insert. The notification exists, which is all we wanted.
            log.info("Event {} was handled concurrently, ignoring the duplicate", event.eventId());
            return Optional.empty();
        }

        deliver(saved);
        stream.publish(saved);
        return Optional.of(saved);
    }

    /**
     * Sends the notification on every channel. A channel that fails is logged and skipped: the notification is
     * already saved, and one broken channel must neither lose it nor block the others.
     * (A real email channel would need its own delivery status and retry: see the outbox in the saga step.)
     */
    private void deliver(Notification notification) {
        for (NotificationChannel channel : channels) {
            try {
                channel.deliver(notification);
            } catch (RuntimeException e) {
                log.warn("Channel {} failed for notification {}", channel.getClass().getSimpleName(),
                        notification.getId(), e);
            }
        }
    }

    /** Builds the readable message. The text is a default: the Angular client can translate from the type. */
    private Notification compose(NotificationType type, String eventId, BookingEvent.Data data) {
        String what = (data.eventTitle() == null || data.eventTitle().isBlank())
                ? "booking #" + data.bookingId()
                : "booking #" + data.bookingId() + " (" + data.eventTitle() + ")";
        String title;
        String message;
        switch (type) {
            case PAYMENT_SUCCEEDED -> {
                title = "Payment received";
                message = "Your payment" + amount(data) + " for " + what + " was received. Your booking is confirmed.";
            }
            case PAYMENT_FAILED -> {
                title = "Payment failed";
                String reason = isBlank(data.reason()) ? "" : " (" + data.reason() + ")";
                message = "Your payment for " + what + " could not be completed" + reason
                        + ". The seats have been released.";
            }
            case BOOKING_CANCELLED -> {
                title = "Booking cancelled";
                message = "Your " + what + " was cancelled."
                        + (Boolean.TRUE.equals(data.refunded()) ? " You have been refunded." : "");
            }
            default -> throw new IllegalStateException("Unhandled type " + type); // keeps the switch exhaustive
        }
        return new Notification(eventId, type, data.customerId(), data.bookingId(), title, message,
                Instant.now(clock), data.customerSub());
    }

    private static String amount(BookingEvent.Data data) {
        // Locale.ROOT: always "300.00", whatever the language of the machine
        return data.amount() == null ? "" : " of " + String.format(Locale.ROOT, "%.2f", data.amount());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // ------------------------------------------------------------------ for the Angular client

    /**
     * The notifications of a user (Keycloak sub), newest first. Page numbers start at 0; the size is kept between 1 and
     * 100 so that a client cannot ask for the whole table.
     */
    public Page<Notification> list(String sub, boolean unreadOnly, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return unreadOnly
                ? notifications.findByCustomerSubAndReadAtIsNullOrderByCreatedAtDescIdDesc(sub, pageable)
                : notifications.findByCustomerSubOrderByCreatedAtDescIdDesc(sub, pageable);
    }

    public long unreadCount(String sub) {
        return notifications.countByCustomerSubAndReadAtIsNull(sub);
    }

    /**
     * Marks one notification as read. Idempotent. A notification of ANOTHER user is answered "not found" (404), not
     * "forbidden": the caller must not even learn that this id exists.
     */
    public Notification markRead(Long id, String sub) {
        return tx.execute(status -> {
            Notification notification = notifications.findById(id)
                    .filter(n -> n.isOwnedBy(sub))
                    .orElseThrow(() -> new ResourceNotFoundException("Notification " + id + " not found"));
            notification.markRead(Instant.now(clock));
            return notifications.save(notification);
        });
    }

    /** Marks every unread notification of a customer as read. Returns how many changed. */
    public int markAllRead(String sub) {
        Integer changed = tx.execute(status -> notifications.markAllRead(sub, Instant.now(clock)));
        return changed == null ? 0 : changed;
    }
}
