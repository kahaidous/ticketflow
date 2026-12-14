package com.ticketflow.bookingservice.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketflow.bookingservice.config.KafkaTopicsProperties;
import com.ticketflow.bookingservice.entities.Booking;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

/** The Kafka publisher alone: a mocked KafkaTemplate, no broker, no Spring context. */
class KafkaBookingEventPublisherTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final KafkaBookingEventPublisher publisher = new KafkaBookingEventPublisher(kafka,
            new KafkaTopicsProperties("t.succeeded", "t.failed", "t.cancelled", 3, 1),
            Clock.fixed(NOW, ZoneOffset.UTC));
    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void sendIsAccepted() {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
    }

    /** Booking 42 of customer 2: 2 seats at 150.00 for "Concert Gnawa". */
    private static Booking booking() {
        Booking booking = new Booking(5L, "Concert Gnawa", 2L, 2, new BigDecimal("150.00"), NOW);
        ReflectionTestUtils.setField(booking, "id", 42L);
        return booking;
    }

    private BookingEventMessage sentTo(String topic) {
        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq(topic), eq("42"), value.capture()); // the key is the booking id
        return json.readValue(value.getValue(), BookingEventMessage.class);
    }

    @Test
    void paymentSucceededGoesToItsTopicWithTheBookingData() {
        Booking booking = booking();
        booking.confirm(7L);

        publisher.paymentSucceeded(booking);

        BookingEventMessage message = sentTo("t.succeeded");
        assertThat(message.eventId()).isEqualTo("booking-42-PaymentSucceeded");
        assertThat(message.eventType()).isEqualTo("PaymentSucceeded");
        assertThat(message.version()).isEqualTo(1);
        assertThat(Instant.parse(message.occurredAt())).isEqualTo(NOW);
        assertThat(message.data().bookingId()).isEqualTo(42L);
        assertThat(message.data().customerId()).isEqualTo(2L);
        assertThat(message.data().amount()).isEqualByComparingTo("300.00");
        assertThat(message.data().paymentId()).isEqualTo(7L);
        assertThat(message.data().eventTitle()).isEqualTo("Concert Gnawa");
        assertThat(message.data().reason()).isNull();
    }

    @Test
    void paymentFailedCarriesTheReasonAndNoPaymentId() {
        publisher.paymentFailed(booking(), "card_declined");

        BookingEventMessage message = sentTo("t.failed");
        assertThat(message.eventType()).isEqualTo("PaymentFailed");
        assertThat(message.data().reason()).isEqualTo("card_declined");
        assertThat(message.data().paymentId()).isNull();
    }

    @Test
    void bookingCancelledTellsWhetherAPaymentWasRefunded() {
        Booking paid = booking();
        paid.confirm(7L);

        publisher.bookingCancelled(paid, true);

        BookingEventMessage message = sentTo("t.cancelled");
        assertThat(message.eventType()).isEqualTo("BookingCancelled");
        assertThat(message.data().refunded()).isTrue();
        assertThat(message.data().paymentId()).isEqualTo(7L);
    }

    @Test
    void cancellingAnUnpaidBookingIsNotARefund() {
        publisher.bookingCancelled(booking(), false);

        BookingEventMessage message = sentTo("t.cancelled");
        assertThat(message.data().refunded()).isFalse();
        assertThat(message.data().paymentId()).isNull();
    }

    @Test
    void theSameFactAlwaysHasTheSameEventId() {
        publisher.paymentFailed(booking(), "a");
        publisher.paymentFailed(booking(), "b");

        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(kafka, times(2)).send(eq("t.failed"), eq("42"), value.capture());
        assertThat(json.readValue(value.getAllValues().get(0), BookingEventMessage.class).eventId())
                .isEqualTo(json.readValue(value.getAllValues().get(1), BookingEventMessage.class).eventId());
    }

    @Test
    void aBrokerThatThrowsNeverBreaksTheCaller() {
        when(kafka.send(anyString(), anyString(), anyString())).thenThrow(new IllegalStateException("broker down"));

        assertThatCode(() -> publisher.paymentSucceeded(booking())).doesNotThrowAnyException();
        assertThatCode(() -> publisher.paymentFailed(booking(), "x")).doesNotThrowAnyException();
        assertThatCode(() -> publisher.bookingCancelled(booking(), false)).doesNotThrowAnyException();
    }

    @Test
    void aDeliveryFailureReportedLaterNeverBreaksTheCaller() {
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("not delivered")));

        assertThatCode(() -> publisher.paymentSucceeded(booking())).doesNotThrowAnyException();
    }
}
