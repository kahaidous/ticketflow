package com.ticketflow.bookingservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Names of the topics booking-service publishes to (prefix {@code ticketflow.kafka.topics}). The defaults are
 * the same as in notification-service, so both sides agree without any configuration.
 *
 * @param paymentSucceeded topic of the "payment succeeded" events
 * @param paymentFailed    topic of the "payment failed" events
 * @param bookingCancelled topic of the "booking cancelled" events
 * @param partitions       partitions of each topic (must match what the consumers expect)
 * @param replicas         replication factor: 1 with a single local broker
 */
@ConfigurationProperties(prefix = "ticketflow.kafka.topics")
public record KafkaTopicsProperties(
        @DefaultValue("ticketflow.payment.succeeded") String paymentSucceeded,
        @DefaultValue("ticketflow.payment.failed") String paymentFailed,
        @DefaultValue("ticketflow.booking.cancelled") String bookingCancelled,
        @DefaultValue("3") int partitions,
        @DefaultValue("1") int replicas) {
}
