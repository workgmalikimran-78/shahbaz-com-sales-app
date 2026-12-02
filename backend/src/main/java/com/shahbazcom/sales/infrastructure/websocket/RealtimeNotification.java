package com.shahbazcom.sales.infrastructure.websocket;

import java.time.Instant;

/** Pushed as JSON to /topic/admin-notifications. */
public record RealtimeNotification(String type, String title, String message, Instant occurredAt) {

    public static RealtimeNotification of(String type, String title, String message) {
        return new RealtimeNotification(type, title, message, Instant.now());
    }
}
