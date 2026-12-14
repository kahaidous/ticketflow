# notification-service

Consumes the TicketFlow business events from **Kafka** and keeps one notification per event and per
customer. It is the first asynchronous service of the project, and the back end of the Angular
notification centre (bell icon, list, "mark as read", live updates).

## Concepts illustrated

- **Kafka consumer**: `@KafkaListener`, consumer group, offsets, partitions.
- **Idempotent consumer**: the same event delivered twice creates one notification (`event_id` is UNIQUE).
- **Error handling**: retries, **Dead Letter Topic** for the messages that can never be processed.
- **Event contract**: JSON with `eventId`, `eventType`, `version`, `occurredAt`, `data` (`events/BookingEvent`).
- **Port/adapter**: `NotificationChannel` (simulated email today, a real one later).
- **Server-Sent Events**: live push of new notifications to the browser.

## Overview

| | |
|---|---|
| Port | 8085 |
| Database | PostgreSQL `notification` (table `notifications`) |
| Consumes | `ticketflow.payment.succeeded`, `ticketflow.payment.failed`, `ticketflow.booking.cancelled` |
| Publishes | only the copies sent to `ticketflow.notification.dlt` (Dead Letter Topic) |
| Configuration | `config-repo/notification-service.yml` (Config Server) |

### Event format

```json
{
  "eventId": "7c1f-...-a91",
  "eventType": "PaymentSucceeded",
  "version": 1,
  "occurredAt": "2026-11-09T10:15:30Z",
  "data": { "bookingId": 42, "customerId": 2, "amount": 300.00, "paymentId": 17, "eventTitle": "Concert" }
}
```

`eventType` is `PaymentSucceeded`, `PaymentFailed` or `BookingCancelled`. Any other type is **ignored** (a
producer may add new event types without breaking this consumer). Use the booking id as the Kafka **key**: all
the events of a booking then arrive in order.

### REST API (for Angular)

| Method | Path | Description |
|---|---|---|
| GET | `/api/notifications?customerId=2&unreadOnly=false&page=0&size=20` | A page, newest first: `{items, page, size, totalElements}` |
| GET | `/api/notifications/unread-count?customerId=2` | `{customerId, unread}`: the number on the bell |
| POST | `/api/notifications/{id}/read` | Mark one as read (idempotent). 404 if unknown |
| POST | `/api/notifications/read-all?customerId=2` | Mark all as read: `{marked}` |
| GET | `/api/notifications/stream?customerId=2` | **SSE** stream: one `notification` event per new notification |

> Until the security step, `customerId` is a trusted parameter (anybody can read anybody's notifications).

## Run

```bash
# 0. Kafka and PostgreSQL (from infra/)
docker compose up -d postgres kafka
# the notification database, if your postgres volume already existed before this service:
docker exec postgres psql -U ticketflow -c "CREATE DATABASE notification;"

# 1. the service (Config Server and Eureka running, as for the other services)
mvn -pl services/notification-service spring-boot:run
```

## Manual test scenario

Publish an event as booking-service will do (the key is the booking id, then `:` and the JSON, on ONE line):

```bash
docker exec -it kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:19092 \
  --topic ticketflow.payment.succeeded --property parse.key=true --property key.separator='|'
# then type (one line):
booking-42|{"eventId":"t-1","eventType":"PaymentSucceeded","version":1,"occurredAt":"2026-11-09T10:15:30Z","data":{"bookingId":42,"customerId":2,"amount":300.00,"paymentId":17,"eventTitle":"Concert"}}
```

| Action | Expected |
|---|---|
| The line above | console log `[EMAIL simulated] to customer 2 ...` |
| `GET /api/notifications?customerId=2` | one notification `PAYMENT_SUCCEEDED`, `read: false` |
| Send the **same line again** | nothing new (duplicate ignored, see the log) |
| `GET /api/notifications/unread-count?customerId=2` | `unread: 1` |
| `POST /api/notifications/1/read` | `read: true`; count falls to 0 |
| Send `this is not json` on the same topic | message in `ticketflow.notification.dlt`, the service keeps running |
| `curl -N "localhost:8085/api/notifications/stream?customerId=2"` then publish a new event | the event appears live in the curl window |

Read the Dead Letter Topic:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:19092 \
  --topic ticketflow.notification.dlt --from-beginning
```

## Tests

```bash
mvn -pl services/notification-service test
```

- `NotificationServiceTest`: business rules, idempotence, unknown or incomplete events.
- `NotificationApiTest`: the REST API and the stream.
- `NotificationEventListenerTest`: JSON parsing without a broker.
- `NotificationKafkaFlowTest`: a **real broker** in the test JVM (`@EmbeddedKafka`): consumption, replay,
  Dead Letter Topic. No Docker needed.

## Limits (on purpose, for later steps)

- booking-service does not publish these events yet: the next step.
- The channel is simulated (a log line). A real email would need its own delivery status and retry.
- The live streams are in the memory of one instance (see `NotificationStream`).
- `customerId` is not authenticated (security step).
