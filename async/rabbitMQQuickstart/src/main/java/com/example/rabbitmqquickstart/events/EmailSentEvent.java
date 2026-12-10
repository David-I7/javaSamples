package com.example.rabbitmqquickstart.events;

import java.time.Instant;

public record EmailSentEvent(
        String orderId,
        String customerEmail,
        Instant sentAt
) {
}
