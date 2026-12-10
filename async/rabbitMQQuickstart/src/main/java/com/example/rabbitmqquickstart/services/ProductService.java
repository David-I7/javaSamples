package com.example.rabbitmqquickstart.services;

import com.example.rabbitmqquickstart.config.RabbitMQConfig;
import com.example.rabbitmqquickstart.dto.OrderRequestItem;
import com.example.rabbitmqquickstart.dto.ProductView;
import com.example.rabbitmqquickstart.events.OrderCreatedEvent;
import com.example.rabbitmqquickstart.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final Map<Long, Product> products = Map.of(
            1L, new Product(1L, "Shampoo", new BigDecimal("10.00")),
            2L, new Product(2L, "Deodorant", new BigDecimal("20.00")),
            3L, new Product(3L, "Soap", new BigDecimal("30.00"))
    );

    private final Map<Long, Integer> stock = new ConcurrentHashMap<>(Map.of(
            1L, 4,
            2L, 3,
            3L, 2
    ));

    public List<ProductView> getAllProducts() {
        return products.values().stream()
                .map(p -> new ProductView(p.id(), p.name(), p.price(), stock.getOrDefault(p.id(), 0)))
                .toList();
    }

    public Optional<Product> findProduct(long productId) {
        return Optional.ofNullable(products.get(productId));
    }

    public int getStock(long productId) {
        return stock.getOrDefault(productId, 0);
    }

    /**
     * Validates that every requested product exists and has enough stock.
     * Returns an error message if validation fails, or empty if everything is available.
     */
    public Optional<String> validateStockAvailability(List<OrderRequestItem> items) {
        if (items == null || items.isEmpty()) {
            return Optional.of("Order must contain at least one item");
        }

        // Aggregate requested quantities per productId in case the same product appears twice
        Map<Long, Integer> requestedByProduct = new HashMap<>();
        for (OrderRequestItem item : items) {
            if (item.quantity() <= 0) {
                return Optional.of("Quantity must be greater than 0 for product " + item.productId());
            }
            if (!products.containsKey(item.productId())) {
                return Optional.of("Product not found: " + item.productId());
            }
            requestedByProduct.merge(item.productId(), item.quantity(), Integer::sum);
        }

        for (Map.Entry<Long, Integer> entry : requestedByProduct.entrySet()) {
            long productId = entry.getKey();
            int requested = entry.getValue();
            int available = stock.getOrDefault(productId, 0);
            if (available < requested) {
                Product product = products.get(productId);
                return Optional.of(String.format(
                        "Out of stock for %s (id=%d): requested %d, available %d",
                        product.name(), productId, requested, available
                ));
            }
        }
        return Optional.empty();
    }

    public BigDecimal calculateTotal(List<OrderRequestItem> items) {
        return items.stream()
                .map(item -> products.get(item.productId()).price()
                        .multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Consumes order.created events and decrements stock asynchronously.
     * Note: In high-concurrency production systems, stock is usually reserved synchronously
     * and compensated on payment.failed to prevent overselling.
     */
    @RabbitListener(queues = RabbitMQConfig.INVENTORY_ORDER_CREATED_QUEUE)
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("[ProductService] Received order.created for orderId={}, decrementing stock", event.orderId());
        for (OrderRequestItem item : event.items()) {
            stock.computeIfPresent(item.productId(), (id, current) -> Math.max(0, current - item.quantity()));
            log.info("[ProductService] Product {} stock is now {}", item.productId(), stock.get(item.productId()));
        }
    }
}
