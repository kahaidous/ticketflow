package com.ticketflow.notificationservice.config;

import com.ticketflow.notificationservice.exceptions.InvalidEventException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Kafka setup that is code rather than configuration: the topics and the error handling.
 * (Connection and (de)serializer settings are in notification-service.yml, under {@code spring.kafka}.)
 */
@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaConfig {

    /**
     * Declares the topics: at startup, Spring's KafkaAdmin creates the ones that do not exist yet
     * (and leaves the others alone). Owner of a topic = the service that publishes on it, but declaring
     * it here too means the start order of the services does not matter in development.
     */
    @Bean
    KafkaAdmin.NewTopics ticketflowTopics(KafkaTopicsProperties topics) {
        return new KafkaAdmin.NewTopics(
                eventTopic(topics.paymentSucceeded(), topics),
                eventTopic(topics.paymentFailed(), topics),
                eventTopic(topics.bookingCancelled(), topics),
                // The DLT has a single partition: it is read by a human, not by a parallel consumer group.
                TopicBuilder.name(topics.dlt()).partitions(1).replicas(topics.replicas()).build());
    }

    private static NewTopic eventTopic(String name, KafkaTopicsProperties topics) {
        return TopicBuilder.name(name).partitions(topics.partitions()).replicas(topics.replicas()).build();
    }

    /**
     * What happens when the listener throws. Spring Boot attaches this bean to the listener container
     * automatically.
     * <ul>
     *   <li>Transient error (database down...): the message is retried 3 times, one second apart.</li>
     *   <li>Permanent error ({@link InvalidEventException}: unreadable or incomplete message): retrying
     *       cannot help, the message goes straight to the Dead Letter Topic.</li>
     *   <li>After the last retry the message is PUBLISHED to the DLT, then the consumer moves on:
     *       one bad message ("poison pill") never blocks the partition.</li>
     * </ul>
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> template, KafkaTopicsProperties topics) {
        // Partition -1 = "let Kafka choose": the DLT does not need the same partition as the original message.
        DeadLetterPublishingRecoverer toDlt = new DeadLetterPublishingRecoverer(template,
                (failedRecord, exception) -> new TopicPartition(topics.dlt(), -1));
        DefaultErrorHandler handler = new DefaultErrorHandler(toDlt, new FixedBackOff(1000L, 3L));
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }
}
