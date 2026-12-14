package com.ticketflow.notificationservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Names of the Kafka topics (prefix {@code ticketflow.kafka.topics}). Every value has a default, so the
 * service works without any configuration and a name can be changed from the Config Server.
 * <p>
 * Naming convention: {@code ticketflow.<domain>.<what happened>}, in the past tense: a topic carries FACTS.
 *
 * @param paymentSucceeded topic of the "payment succeeded" events (published by booking-service)
 * @param paymentFailed    topic of the "payment failed" events
 * @param bookingCancelled topic of the "booking cancelled" events
 * @param dlt              Dead Letter Topic: where the messages that cannot be processed are parked
 * @param partitions       partitions of the three event topics (= maximum parallelism of the consumer group)
 * @param replicas         replication factor: 1 with a single local broker, 3 in production
 */
@ConfigurationProperties(prefix = "ticketflow.kafka.topics")
public record KafkaTopicsProperties(
        @DefaultValue("ticketflow.payment.succeeded") String paymentSucceeded,
        @DefaultValue("ticketflow.payment.failed") String paymentFailed,
        @DefaultValue("ticketflow.booking.cancelled") String bookingCancelled,
        @DefaultValue("ticketflow.notification.dlt") String dlt,
        @DefaultValue("3") int partitions,
        @DefaultValue("1") int replicas) {
}
