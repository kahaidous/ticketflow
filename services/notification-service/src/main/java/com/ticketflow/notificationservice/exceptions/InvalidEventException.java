package com.ticketflow.notificationservice.exceptions;

/**
 * The message received from Kafka cannot be used: not valid JSON, or a mandatory field is missing.
 * It is a PERMANENT error (the same message will never become valid): the error handler does not retry it
 * and sends it to the Dead Letter Topic.
 */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }

    public InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
