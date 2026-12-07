package com.ticketflow.notificationservice.messaging;

import static com.ticketflow.notificationservice.TestEvents.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketflow.notificationservice.exceptions.InvalidEventException;
import com.ticketflow.notificationservice.repos.NotificationRepo;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * The listener method called by hand with a ConsumerRecord: parsing and persistence are tested without any
 * broker. The real broker is used by NotificationKafkaFlowTest.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:listenertest;DB_CLOSE_DELAY=-1")
class NotificationEventListenerTest {

    @Autowired NotificationEventListener listener;
    @Autowired NotificationRepo repo;

    @BeforeEach
    void emptyTable() {
        repo.deleteAll();
    }

    private static ConsumerRecord<String, String> record(String value) {
        return new ConsumerRecord<>("ticketflow.payment.succeeded", 0, 0L, "booking-42", value);
    }

    @Test
    void aValidJsonMessageBecomesANotification() {
        listener.onMessage(record(json("e-1", "PaymentSucceeded", 2, 42)));

        assertThat(repo.findAll()).singleElement()
                .satisfies(n -> {
                    assertThat(n.getCustomerId()).isEqualTo(2L);
                    assertThat(n.getBookingId()).isEqualTo(42L);
                });
    }

    @Test
    void aFieldAddedByANewerProducerDoesNotBreakTheConsumer() {
        String withExtraField = json("e-1", "PaymentSucceeded", 2, 42).replace("\"version\":1", "\"version\":2,\"newField\":\"x\"");

        listener.onMessage(record(withExtraField));

        assertThat(repo.count()).isEqualTo(1);
    }

    @Test
    void textThatIsNotJsonIsAPermanentError() {
        assertThatThrownBy(() -> listener.onMessage(record("this is not json")))
                .isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> listener.onMessage(record(null)))
                .isInstanceOf(InvalidEventException.class);
        assertThat(repo.count()).isZero();
    }
}
