package com.example.rabbitmqquickstart.model;

public enum OrderStatus {
    PENDING_PAYMENT,
    PAID,
    COMPLETED,
    EMAIL_FAILED_DLQ
}
