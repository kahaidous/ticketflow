package com.ticketflow.notificationservice.service;

import com.ticketflow.notificationservice.dto.NotificationResponse;
import com.ticketflow.notificationservice.entities.Notification;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Live push to the browsers, with Server-Sent Events (SSE): the Angular app opens ONE long HTTP request
 * ({@code new EventSource(".../api/notifications/stream")}) and the server writes an event on it
 * each time a notification is created for that customer. One direction (server to browser), plain HTTP, and
 * the browser reconnects by itself: simpler than WebSocket for a notification bell.
 * <p>
 * The connections are kept IN MEMORY, per instance of this service. With several instances, a customer
 * connected to instance A would not see the notifications consumed by instance B. The usual fix is to make
 * every instance read ALL events (one consumer group per instance) or to add a shared broker/cache. Out of
 * scope here: the list endpoint always remains the source of truth, the stream is only a hint to refresh.
 */
@Component
public class NotificationStream {

    private static final Logger log = LoggerFactory.getLogger(NotificationStream.class);

    /** A connection is closed after 30 minutes; the browser then reconnects automatically. */
    private static final long TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

    private final Map<String, Set<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

    /** Opens a stream for a user (Keycloak sub). Called by the controller, which returns the emitter to Spring MVC. */
    public SseEmitter subscribe(String sub) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emittersByUser.compute(sub, (id, current) -> {
            Set<SseEmitter> emitters = (current == null) ? new CopyOnWriteArraySet<>() : current;
            emitters.add(emitter);
            return emitters;
        });
        // Forget the connection when it ends, whatever the reason (client left, timeout, error)
        emitter.onCompletion(() -> remove(sub, emitter));
        emitter.onTimeout(() -> remove(sub, emitter));
        emitter.onError(error -> remove(sub, emitter));
        try {
            // A first event right away: the browser knows the connection is open
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException | IllegalStateException e) {
            remove(sub, emitter);
        }
        return emitter;
    }

    /** Pushes a new notification to every open stream of its customer. Silent if nobody is connected. */
    public void publish(Notification notification) {
        if (notification.getCustomerSub() == null) {
            return; // no known owner: nobody to push to
        }
        Set<SseEmitter> emitters = emittersByUser.get(notification.getCustomerSub());
        if (emitters == null) {
            return;
        }
        NotificationResponse payload = NotificationResponse.from(notification);
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .id(String.valueOf(notification.getId()))
                        .name("notification")
                        .data(payload, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException e) {
                // The browser is gone: drop the connection, never fail the processing of the Kafka event
                log.debug("Dropping a closed stream of user {}", notification.getCustomerSub());
                remove(notification.getCustomerSub(), emitter);
            }
        }
    }

    private void remove(String sub, SseEmitter emitter) {
        emittersByUser.computeIfPresent(sub, (id, emitters) -> {
            emitters.remove(emitter);
            return emitters.isEmpty() ? null : emitters; // returning null removes the entry
        });
    }
}
