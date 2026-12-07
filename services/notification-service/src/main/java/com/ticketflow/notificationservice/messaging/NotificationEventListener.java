package com.ticketflow.notificationservice.messaging;

import com.ticketflow.notificationservice.events.BookingEvent;
import com.ticketflow.notificationservice.exceptions.InvalidEventException;
import com.ticketflow.notificationservice.service.NotificationService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Kafka entry point of the service. Spring starts a consumer that reads the three topics and calls
 * {@link #onMessage} for each message.
 * <p>
 * The group id is what makes several instances SHARE the work: the instances of notification-service that use
 * the same group split the partitions between them, and each message reaches only one of them. The topics
 * and the group id are read from the configuration (the text after ":" is the default value).
 * <p>
 * The message is received as plain TEXT and parsed here, on purpose: a message that is not valid JSON then
 * becomes an {@link InvalidEventException} that WE control (straight to the Dead Letter Topic). With a
 * deserializer configured in Kafka, a bad message would fail before reaching this code.
 */
@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationService service;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public NotificationEventListener(NotificationService service) {
        this.service = service;
    }

    @KafkaListener(
            topics = {
                    "${ticketflow.kafka.topics.payment-succeeded:ticketflow.payment.succeeded}",
                    "${ticketflow.kafka.topics.payment-failed:ticketflow.payment.failed}",
                    "${ticketflow.kafka.topics.booking-cancelled:ticketflow.booking.cancelled}"},
            groupId = "${spring.kafka.consumer.group-id:notification-service}")
    public void onMessage(ConsumerRecord<String, String> message) {
        log.debug("Received {}-{}@{} key={}", message.topic(), message.partition(), message.offset(), message.key());
        // If this method throws, the error handler (config/KafkaConfig) retries or parks the message in the DLT.
        // If it returns, the offset is committed: the message is considered processed.
        service.handle(parse(message));
    }

    /** Package-visible so that the tests can call it without a broker. */
    BookingEvent parse(ConsumerRecord<String, String> message) {
        if (message.value() == null) {
            throw new InvalidEventException("Empty message on " + message.topic());
        }
        try {
            return mapper.readValue(message.value(), BookingEvent.class);
        } catch (RuntimeException e) {
            // Not valid JSON, or a field of the wrong type: this message will never work, however many retries
            throw new InvalidEventException("Unreadable message on " + message.topic() + " (offset "
                    + message.offset() + "): " + e.getMessage(), e);
        }
    }
}
