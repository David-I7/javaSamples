package com.example.rabbitmqquickstart.dto;

import java.math.BigDecimal;

public record ProductView(long id, String name, BigDecimal price, int stock) {
}
