package com.example.rabbitmqquickstart.dto;

import java.util.List;

public record OrderRequest(
        List<OrderRequestItem> items,
        String customerEmail,
        boolean simulateEmailFailure
) {
    public OrderRequest {
        if (customerEmail == null || customerEmail.isBlank()) {
            customerEmail = "customer@example.com";
        }
    }
}
