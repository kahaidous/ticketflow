package com.ticketflow.notificationservice.dto;

import com.ticketflow.notificationservice.entities.Notification;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * One page of notifications. A small record of our own rather than Spring's Page: the JSON shape is then
 * ours, stable, and easy to type in Angular (an interface with these four fields).
 */
public record NotificationPage(List<NotificationResponse> items, int page, int size, long totalElements) {

    public static NotificationPage from(Page<Notification> page) {
        return new NotificationPage(page.getContent().stream().map(NotificationResponse::from).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
