package com.demo.app;

import com.demo.service.OrderService;

public class Main {
    public static void main(String[] args) {
        var order = new OrderService().sampleOrder();
        System.out.println("Order ID: " + order.id());
        System.out.println("Order Cents: " + order.cents());
    }
}
