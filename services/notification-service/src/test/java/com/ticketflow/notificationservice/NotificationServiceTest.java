package com.ticketflow.notificationservice;

import static com.ticketflow.notificationservice.TestEvents.event;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketflow.notificationservice.entities.Notification;
import com.ticketflow.notificationservice.entities.NotificationType;
import com.ticketflow.notificationservice.events.BookingEvent;
import com.ticketflow.notificationservice.exceptions.InvalidEventException;
import com.ticketflow.notificationservice.repos.NotificationRepo;
import com.ticketflow.notificationservice.service.NotificationService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The business rules, without Kafka: the service is called directly with an event. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:servicetest;DB_CLOSE_DELAY=-1")
class NotificationServiceTest {

    @Autowired NotificationService service;
    @Autowired NotificationRepo repo;

    @BeforeEach
    void emptyTable() {
        repo.deleteAll();
    }

    @Test
    void aPaymentSucceededEventCreatesANotificationForTheCustomer() {
        Optional<Notification> created = service.handle(event("e-1", "PaymentSucceeded", 2L, 42L));

        assertThat(created).isPresent();
        Notification n = created.get();
        assertThat(n.getType()).isEqualTo(NotificationType.PAYMENT_SUCCEEDED);
        assertThat(n.getCustomerId()).isEqualTo(2L);
        assertThat(n.getBookingId()).isEqualTo(42L);
        assertThat(n.getMessage()).contains("300.00").contains("booking #42").contains("Concert");
        assertThat(n.isRead()).isFalse();
    }

    @Test
    void eachEventTypeHasItsOwnNotificationType() {
        service.handle(event("e-1", "PaymentSucceeded", 2L, 1L));
        service.handle(event("e-2", "PaymentFailed", 2L, 2L));
        service.handle(event("e-3", "BookingCancelled", 2L, 3L));

        assertThat(repo.findAll()).extracting(Notification::getType)
                .containsExactlyInAnyOrder(NotificationType.PAYMENT_SUCCEEDED, NotificationType.PAYMENT_FAILED,
                        NotificationType.BOOKING_CANCELLED);
    }

    @Test
    void theSameEventDeliveredTwiceCreatesOneNotification() {
        assertThat(service.handle(event("e-1", "PaymentSucceeded", 2L, 42L))).isPresent();
        assertThat(service.handle(event("e-1", "PaymentSucceeded", 2L, 42L))).isEmpty();

        assertThat(repo.count()).isEqualTo(1);
    }

    @Test
    void anUnknownEventTypeIsIgnoredNotRejected() {
        assertThat(service.handle(event("e-1", "SeatMapUpdated", 2L, 42L))).isEmpty();

        assertThat(repo.count()).isZero();
    }

    @Test
    void anIncompleteEventIsRejectedAsPermanentlyInvalid() {
        BookingEvent noCustomer = event("e-1", "PaymentSucceeded", null, 42L);
        BookingEvent noEventId = event(null, "PaymentSucceeded", 2L, 42L);

        assertThatThrownBy(() -> service.handle(noCustomer)).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> service.handle(noEventId)).isInstanceOf(InvalidEventException.class);
        assertThat(repo.count()).isZero();
    }

    @Test
    void markingAsReadIsIdempotentAndUpdatesTheUnreadCount() {
        Long id = service.handle(event("e-1", "PaymentSucceeded", 2L, 42L)).orElseThrow().getId();
        service.handle(event("e-2", "PaymentFailed", 2L, 43L));
        assertThat(service.unreadCount("sub-2")).isEqualTo(2);

        Notification first = service.markRead(id, "sub-2");
        Notification second = service.markRead(id, "sub-2");

        assertThat(first.getReadAt()).isNotNull().isEqualTo(second.getReadAt()); // the first reading date is kept
        assertThat(service.unreadCount("sub-2")).isEqualTo(1);
        assertThat(service.markAllRead("sub-2")).isEqualTo(1);
        assertThat(service.unreadCount("sub-2")).isZero();
    }
}
