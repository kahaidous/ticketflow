package com.ticketflow.notificationservice.dto;

/** Result of "mark all as read": how many notifications changed. */
public record MarkedResponse(int marked) {
}
