package com.ticketflow.notificationservice.controllers;

import com.ticketflow.notificationservice.dto.MarkedResponse;
import com.ticketflow.notificationservice.dto.NotificationPage;
import com.ticketflow.notificationservice.dto.NotificationResponse;
import com.ticketflow.notificationservice.dto.UnreadCountResponse;
import com.ticketflow.notificationservice.service.NotificationService;
import com.ticketflow.notificationservice.service.NotificationStream;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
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
 * SECURITY: the user is NEVER given by a parameter any more. It comes from the validated token
 * ({@code authentication.getName()} is the Keycloak "sub"), so nobody can read somebody else's notifications.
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

    /** A page of the caller's notifications, newest first. {@code ?unreadOnly=true} keeps the unread ones only. */
    @GetMapping
    NotificationPage list(Authentication auth,
                          @RequestParam(defaultValue = "false") boolean unreadOnly,
                          @RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "20") int size) {
        return NotificationPage.from(service.list(auth.getName(), unreadOnly, page, size));
    }

    /** The number for the bell icon (the caller's unread notifications). */
    @GetMapping("/unread-count")
    UnreadCountResponse unreadCount(Authentication auth) {
        return new UnreadCountResponse(service.unreadCount(auth.getName()));
    }

    /** Marks one of the caller's notifications as read (404 if it does not exist or is not his). */
    @PostMapping("/{id}/read")
    NotificationResponse markRead(@PathVariable Long id, Authentication auth) {
        return NotificationResponse.from(service.markRead(id, auth.getName()));
    }

    /** Marks all the caller's notifications as read. */
    @PostMapping("/read-all")
    MarkedResponse markAllRead(Authentication auth) {
        return new MarkedResponse(service.markAllRead(auth.getName()));
    }

    /**
     * Live stream (Server-Sent Events) of the caller's notifications. The browser class {@code EventSource} cannot
     * send an Authorization header: from Angular use a fetch-based SSE client (for example
     * {@code @microsoft/fetch-event-source}) that sends "Authorization: Bearer ...".
     * The "notification" events carry the same JSON as the list items. On (re)connection, load the list
     * once: events published while the browser was disconnected are not replayed by the stream.
     */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter stream(Authentication auth) {
        return stream.subscribe(auth.getName());
    }
}
