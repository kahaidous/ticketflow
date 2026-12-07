package com.ticketflow.notificationservice.controllers;

import com.ticketflow.notificationservice.dto.MarkedResponse;
import com.ticketflow.notificationservice.dto.NotificationPage;
import com.ticketflow.notificationservice.dto.NotificationResponse;
import com.ticketflow.notificationservice.dto.UnreadCountResponse;
import com.ticketflow.notificationservice.service.NotificationService;
import com.ticketflow.notificationservice.service.NotificationStream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The API of the Angular notification centre.
 * <p>
 * SECURITY NOTE: until the security step (Keycloak), the customer is given by the {@code customerId}
 * parameter and trusted, like in booking-service: anybody can read anybody's notifications. The identity
 * will then come from the token and the parameter will disappear.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;
    private final NotificationStream stream;

    public NotificationController(NotificationService service, NotificationStream stream) {
        this.service = service;
        this.stream = stream;
    }

    /** A page of notifications, newest first. {@code ?unreadOnly=true} keeps the unread ones only. */
    @GetMapping
    NotificationPage list(@RequestParam Long customerId,
                          @RequestParam(defaultValue = "false") boolean unreadOnly,
                          @RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "20") int size) {
        return NotificationPage.from(service.list(customerId, unreadOnly, page, size));
    }

    /** The number for the bell icon. */
    @GetMapping("/unread-count")
    UnreadCountResponse unreadCount(@RequestParam Long customerId) {
        return new UnreadCountResponse(customerId, service.unreadCount(customerId));
    }

    @PostMapping("/{id}/read")
    NotificationResponse markRead(@PathVariable Long id) {
        return NotificationResponse.from(service.markRead(id));
    }

    @PostMapping("/read-all")
    MarkedResponse markAllRead(@RequestParam Long customerId) {
        return new MarkedResponse(service.markAllRead(customerId));
    }

    /**
     * Live stream (Server-Sent Events). From Angular:
     * <pre>
     * const source = new EventSource('/notification-service/api/notifications/stream?customerId=2');
     * source.addEventListener('notification', e => { const n = JSON.parse(e.data); ... });
     * </pre>
     * The "notification" events carry the same JSON as the list items. On (re)connection, load the list
     * once: events published while the browser was disconnected are not replayed by the stream.
     */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter stream(@RequestParam Long customerId) {
        return stream.subscribe(customerId);
    }
}
