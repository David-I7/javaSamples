package com.example.rabbitmqquickstart.model;

import java.time.Instant;

public record OrderStatusEvent(
        OrderStatus status,
        String message,
        Instant timestamp
) {
}
