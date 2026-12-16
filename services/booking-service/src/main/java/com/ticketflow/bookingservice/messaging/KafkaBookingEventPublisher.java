package com.ticketflow.bookingservice.messaging;

import com.ticketflow.bookingservice.config.KafkaTopicsProperties;
import com.ticketflow.bookingservice.entities.Booking;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends the booking events to Kafka. The message KEY is the booking id: every event of one booking goes to the
 * same partition, so the consumers see them in the order they happened.
 * <p>
 * {@code send} is asynchronous: it returns at once and the result arrives later (logged here). It can only block
 * briefly while the producer looks for the broker, bounded by {@code max.block.ms} (see application.properties).
 */
public class KafkaBookingEventPublisher implements BookingEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaBookingEventPublisher.class);
    private static final int FORMAT_VERSION = 1;

    private final KafkaTemplate<String, String> kafka;
    private final KafkaTopicsProperties topics;
    private final Clock clock;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public KafkaBookingEventPublisher(KafkaTemplate<String, String> kafka, KafkaTopicsProperties topics, Clock clock) {
        this.kafka = kafka;
        this.topics = topics;
        this.clock = clock;
    }

    @Override
    public void paymentSucceeded(Booking booking) {
        publish(topics.paymentSucceeded(), "PaymentSucceeded", booking, booking.getPaymentId(), null, null);
    }

    @Override
    public void paymentFailed(Booking booking, String reason) {
        publish(topics.paymentFailed(), "PaymentFailed", booking, null, reason, null);
    }

    @Override
    public void bookingCancelled(Booking booking, boolean refunded) {
        publish(topics.bookingCancelled(), "BookingCancelled", booking, booking.getPaymentId(), null, refunded);
    }

    private void publish(String topic, String eventType, Booking booking, Long paymentId, String reason,
                         Boolean refunded) {
        try {
            BookingEventMessage message = new BookingEventMessage(
                    "booking-" + booking.getId() + "-" + eventType,
                    eventType,
                    FORMAT_VERSION,
                    Instant.now(clock).toString(),
                    new BookingEventMessage.Data(booking.getId(), booking.getCustomerId(), booking.getTotalPrice(),
                            paymentId, booking.getEventTitle(), reason, refunded, booking.getCustomerSub()));
            String key = String.valueOf(booking.getId());

            kafka.send(topic, key, mapper.writeValueAsString(message))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.error("Event {} for booking {} was NOT delivered to {}", eventType, booking.getId(),
                                    topic, error);
                        } else {
                            log.debug("Event {} for booking {} sent to {}", eventType, booking.getId(), topic);
                        }
                    });
        } catch (RuntimeException e) {
            // Never fail the booking operation because of the broker (see BookingEventPublisher).
            log.error("Event {} for booking {} could not be sent to {}", eventType, booking.getId(), topic, e);
        }
    }
}
