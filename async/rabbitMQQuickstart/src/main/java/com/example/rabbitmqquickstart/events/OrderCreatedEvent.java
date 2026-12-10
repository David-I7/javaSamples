package com.example.rabbitmqquickstart.events;

import com.example.rabbitmqquickstart.dto.OrderRequestItem;

import java.math.BigDecimal;
import java.util.List;

public record OrderCreatedEvent(
        String orderId,
        List<OrderRequestItem> items,
        BigDecimal totalAmount,
        String customerEmail,
        boolean simulateEmailFailure
) {
}
