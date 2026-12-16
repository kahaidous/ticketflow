package com.ticketflow.notificationservice.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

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
@Data
@NoArgsConstructor // required by JPA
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

    /**
     * The Keycloak "sub" of the customer: the REAL owner. The API only returns the notifications whose owner is the
     * caller. Nullable: an event published before the security step has no sub, its notification is visible to nobody.
     */
    @Column(length = 100)
    private String customerSub;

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


    /** Idempotent: marking an already read notification keeps the first reading date. */
    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    /** True when the notification belongs to the user whose Keycloak id is {@code sub}. */
    public boolean isOwnedBy(String sub) {
        return customerSub != null && customerSub.equals(sub);
    }

    public boolean isRead() { return readAt != null; }

    public  Notification(String eventId, NotificationType type, Long customerId, Long bookingId,
                 String title, String message, Instant createdAt, String customerSub) {
        this.customerSub = customerSub;
        this.eventId = eventId;
        this.type = type;
        this.customerId = customerId;
        this.bookingId = bookingId;
        this.title = title;
        this.message = message;
        this.createdAt = createdAt;
    }
}
