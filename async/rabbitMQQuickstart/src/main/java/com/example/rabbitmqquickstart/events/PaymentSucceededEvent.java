package com.example.rabbitmqquickstart.events;

import java.math.BigDecimal;

public record PaymentSucceededEvent(
        String orderId,
        String paymentId,
        BigDecimal amount,
        String customerEmail,
        boolean simulateEmailFailure
) {
}
