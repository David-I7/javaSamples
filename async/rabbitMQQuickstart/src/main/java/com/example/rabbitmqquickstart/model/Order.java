package com.example.rabbitmqquickstart.model;

import com.example.rabbitmqquickstart.dto.OrderRequestItem;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class Order {
    private final String orderId;
    private final List<OrderRequestItem> items;
    private final BigDecimal totalAmount;
    private final String customerEmail;
    private volatile OrderStatus status;
    private final List<OrderStatusEvent> history = new CopyOnWriteArrayList<>();

    public Order(String orderId, List<OrderRequestItem> items, BigDecimal totalAmount, String customerEmail) {
        this.orderId = orderId;
        this.items = List.copyOf(items);
        this.totalAmount = totalAmount;
        this.customerEmail = customerEmail;
        addStatusEvent(OrderStatus.PENDING_PAYMENT, "Order created and awaiting payment");
    }

    public OrderStatusEvent addStatusEvent(OrderStatus newStatus, String message) {
        this.status = newStatus;
        OrderStatusEvent event = new OrderStatusEvent(newStatus, message, Instant.now());
        this.history.add(event);
        return event;
    }

    public String getOrderId() {
        return orderId;
    }

    public List<OrderRequestItem> getItems() {
        return items;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public List<OrderStatusEvent> getHistory() {
        return List.copyOf(history);
    }
}
