package com.demo.service;

import com.demo.model.Order;

public class OrderService {
    public Order sampleOrder() {
        return new Order("123", 1000);
    }
}
