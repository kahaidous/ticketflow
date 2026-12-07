package com.ticketflow.notificationservice.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * One message for one customer, created from one Kafka event. This is what the Angular notification
 * centre (bell icon, list, "mark as read") shows.
 * <p>
 * No foreign key to another service's data: {@code customerId} and {@code bookingId} are plain numbers,
 * each service owns its database. (A database index on {@code customer_id} will be added with the Flyway
 * migrations, when the volume justifies it.)
 */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Identifier of the Kafka event that produced this notification. UNIQUE: this is the idempotency
     * guard. Kafka delivers "at least once"; if the same event arrives twice (rebalance, restart), the
     * database refuses the second notification.
     */
    @Column(nullable = false, unique = true, length = 64)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private Long bookingId;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Null while the customer has not read it. */
    private Instant readAt;

    protected Notification() { // required by JPA
    }

    public Notification(String eventId, NotificationType type, Long customerId, Long bookingId,
                        String title, String message, Instant createdAt) {
        this.eventId = eventId;
        this.type = type;
        this.customerId = customerId;
        this.bookingId = bookingId;
        this.title = title;
        this.message = message;
        this.createdAt = createdAt;
    }

    /** Idempotent: marking an already read notification keeps the first reading date. */
    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    public boolean isRead() { return readAt != null; }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public NotificationType getType() { return type; }
    public Long getCustomerId() { return customerId; }
    public Long getBookingId() { return bookingId; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }
}
