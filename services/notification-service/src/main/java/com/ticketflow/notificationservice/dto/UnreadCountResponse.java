package com.ticketflow.notificationservice.dto;

/** The number on the bell icon. */
public record UnreadCountResponse(Long customerId, long unread) {
}
