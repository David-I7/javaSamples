package com.example.rabbitmqquickstart.dto;

import java.math.BigDecimal;

public record PaymentWebhookPayload(
        String orderId,
        String paymentId,
        BigDecimal amount,
        String customerEmail,
        boolean simulateEmailFailure
) {
}
