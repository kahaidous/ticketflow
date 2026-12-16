package com.ticketflow.bookingservice.entities;

import com.ticketflow.bookingservice.exceptions.BookingRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long eventId;

    /** Copied when booking: the title (and the price) shown later must not change if the event does. */
    @Column(nullable = false, length = 150)
    private String eventTitle;

    /** A business reference given by the client (for the notifications). It is NOT used for security: see customerSub. */
    @Column(nullable = false)
    private Long customerId;

    /**
     * The Keycloak "sub" of the user who booked: the REAL owner. Only this user (or an ADMIN) may read, pay or cancel
     * the booking. Nullable: bookings created before the security step have no owner, so only an ADMIN can touch them.
     */
    @Column(length = 100)
    private String customerSub;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status = BookingStatus.PENDING;

    /** Id of the payment in payment-service (no foreign key: another database). Null until paid. */
    private Long paymentId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Booking() { // required by JPA
    }

    public Booking(Long eventId, String eventTitle, Long customerId, int quantity,
                   BigDecimal unitPrice, Instant createdAt) {
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1");
        }
        this.eventId = eventId;
        this.eventTitle = eventTitle;
        this.customerId = customerId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity));
        this.createdAt = createdAt;
    }

    /** Same as above, and remembers WHO booked (the "sub" claim of the token). */
    public Booking(Long eventId, String eventTitle, Long customerId, int quantity,
                   BigDecimal unitPrice, Instant createdAt, String customerSub) {
        this(eventId, eventTitle, customerId, quantity, unitPrice, createdAt);
        this.customerSub = customerSub;
    }

    /** True when the booking belongs to the user whose Keycloak id is {@code sub}. */
    public boolean isOwnedBy(String sub) {
        return customerSub != null && customerSub.equals(sub);
    }

    /** PENDING -> CONFIRMED, once the payment succeeded. A free booking has no payment (paymentId null). */
    public void confirm(Long paymentId) {
        if (status != BookingStatus.PENDING) {
            throw new BookingRuleException("Only a pending booking can be confirmed");
        }
        status = BookingStatus.CONFIRMED;
        this.paymentId = paymentId;
    }

    /** PENDING or CONFIRMED -> CANCELLED. */
    public void cancel() {
        if (status == BookingStatus.CANCELLED) {
            throw new BookingRuleException("The booking is already cancelled");
        }
        status = BookingStatus.CANCELLED;
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public String getEventTitle() { return eventTitle; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerSub() { return customerSub; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public BookingStatus getStatus() { return status; }
    public Long getPaymentId() { return paymentId; }
    public Instant getCreatedAt() { return createdAt; }
}
