package com.ticketflow.notificationservice;

import static com.ticketflow.notificationservice.TestEvents.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import com.ticketflow.notificationservice.repos.NotificationRepo;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;

/**
 * The whole chain with a REAL Kafka broker running inside the test JVM (@EmbeddedKafka, no Docker needed):
 * publish on a topic, the listener consumes, the notification is in the database. Also proves the two
 * behaviours that matter most in production: a replayed event is ignored, and an unreadable message is parked
 * in the Dead Letter Topic instead of blocking the consumer.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:kafkaflowtest;DB_CLOSE_DELAY=-1",
        // the broker started by @EmbeddedKafka
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        // switched back on (the shared test properties turn them off)
        "spring.kafka.listener.auto-startup=true",
        "spring.kafka.admin.auto-create=true",
        // a consumer group created after the message was sent must still read it
        "spring.kafka.consumer.auto-offset-reset=earliest"})
@EmbeddedKafka(partitions = 3)
@DirtiesContext
class NotificationKafkaFlowTest {

    private static final String PAYMENT_SUCCEEDED = "ticketflow.payment.succeeded";
    private static final String DLT = "ticketflow.notification.dlt";

    /** A second consumer, only in the tests, that records what arrives in the Dead Letter Topic. */
    @TestConfiguration
    static class DltCapture {
        final BlockingQueue<ConsumerRecord<String, String>> received = new LinkedBlockingQueue<>();

        @KafkaListener(topics = DLT, groupId = "dlt-capture")
        void capture(ConsumerRecord<String, String> message) {
            received.add(message);
        }
    }

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired NotificationRepo repo;
    @Autowired DltCapture dlt;

    @BeforeEach
    void emptyTable() {
        repo.deleteAll();
        dlt.received.clear();
    }

    @Test
    void anEventPublishedOnKafkaBecomesANotification() throws Exception {
        kafka.send(PAYMENT_SUCCEEDED, "booking-42", json("k-1", "PaymentSucceeded", 2, 42)).get();

        awaitTrue(() -> repo.count() == 1);
        assertThat(repo.findAll().get(0).getCustomerId()).isEqualTo(2L);
    }

    @Test
    void aReplayedEventIsHandledOnce() throws Exception {
        // Same key = same partition = processed in this order
        kafka.send(PAYMENT_SUCCEEDED, "booking-50", json("k-2", "PaymentSucceeded", 2, 50)).get();
        kafka.send(PAYMENT_SUCCEEDED, "booking-50", json("k-2", "PaymentSucceeded", 2, 50)).get(); // the replay
        kafka.send(PAYMENT_SUCCEEDED, "booking-50", json("k-3", "PaymentFailed", 2, 50)).get();

        // When k-3 is there, the replay of k-2 (sent before it) has necessarily been processed too
        awaitTrue(() -> repo.count() == 2);
        assertThat(repo.findAll()).extracting("eventId").containsExactlyInAnyOrder("k-2", "k-3");
    }

    @Test
    void anUnreadableMessageGoesToTheDeadLetterTopicAndDoesNotBlockTheNextOne() throws Exception {
        kafka.send(PAYMENT_SUCCEEDED, "booking-60", "this is not json").get();
        kafka.send(PAYMENT_SUCCEEDED, "booking-60", json("k-4", "PaymentSucceeded", 2, 60)).get();

        ConsumerRecord<String, String> parked = dlt.received.poll(15, TimeUnit.SECONDS);
        assertThat(parked).isNotNull();
        assertThat(parked.value()).isEqualTo("this is not json");
        awaitTrue(() -> repo.count() == 1); // the valid message behind it was processed
    }

    private static void awaitTrue(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 20_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("The condition was not met within 20 seconds");
            }
            Thread.sleep(100);
        }
    }
}
