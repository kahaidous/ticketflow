package com.ticketflow.bookingservice.config;

import com.ticketflow.bookingservice.messaging.BookingEventPublisher;
import com.ticketflow.bookingservice.messaging.KafkaBookingEventPublisher;
import com.ticketflow.bookingservice.messaging.NoOpBookingEventPublisher;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * Kafka is ON by default. {@code ticketflow.kafka.publish-enabled=false} replaces the publisher by one that does
 * nothing and creates no topic: the tests use it, so they need no broker.
 */
@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaPublisherConfig {

    private static final String ENABLED = "ticketflow.kafka.publish-enabled";

    @Bean
    @ConditionalOnProperty(name = ENABLED, havingValue = "true", matchIfMissing = true)
    BookingEventPublisher kafkaBookingEventPublisher(KafkaTemplate<String, String> kafka,
                                                     KafkaTopicsProperties topics, Clock clock) {
        return new KafkaBookingEventPublisher(kafka, topics, clock);
    }

    @Bean
    @ConditionalOnProperty(name = ENABLED, havingValue = "false")
    BookingEventPublisher noOpBookingEventPublisher() {
        return new NoOpBookingEventPublisher();
    }

    /**
     * Creates the topics at startup if they do not exist (same names and partitions as notification-service, so
     * it does not matter which of the two starts first). Creating an existing topic with the same settings is
     * a no-op.
     */
    @Bean
    @ConditionalOnProperty(name = ENABLED, havingValue = "true", matchIfMissing = true)
    KafkaAdmin.NewTopics bookingTopics(KafkaTopicsProperties topics) {
        return new KafkaAdmin.NewTopics(
                topic(topics.paymentSucceeded(), topics),
                topic(topics.paymentFailed(), topics),
                topic(topics.bookingCancelled(), topics));
    }

    private static org.apache.kafka.clients.admin.NewTopic topic(String name, KafkaTopicsProperties topics) {
        return TopicBuilder.name(name).partitions(topics.partitions()).replicas(topics.replicas()).build();
    }
}
