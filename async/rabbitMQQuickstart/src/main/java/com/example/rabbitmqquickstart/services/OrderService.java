package com.example.rabbitmqquickstart.services;

import com.example.rabbitmqquickstart.config.RabbitMQConfig;
import com.example.rabbitmqquickstart.dto.OrderRequest;
import com.example.rabbitmqquickstart.events.EmailSentEvent;
import com.example.rabbitmqquickstart.events.OrderCreatedEvent;
import com.example.rabbitmqquickstart.events.PaymentSucceededEvent;
import com.example.rabbitmqquickstart.model.Order;
import com.example.rabbitmqquickstart.model.OrderStatus;
import com.example.rabbitmqquickstart.model.OrderStatusEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final ProductService productService;
    private final RabbitTemplate rabbitTemplate;
    private final OrderUpdateBroadcaster broadcaster;
    private final Map<String, Order> orders = new ConcurrentHashMap<>();

    public OrderService(
            ProductService productService,
            RabbitTemplate rabbitTemplate,
            OrderUpdateBroadcaster broadcaster
    ) {
        this.productService = productService;
        this.rabbitTemplate = rabbitTemplate;
        this.broadcaster = broadcaster;
    }

    public Order placeOrder(OrderRequest request) {
        Optional<String> stockError = productService.validateStockAvailability(request.items());
        if (stockError.isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, stockError.get());
        }

        String orderId = "ord_" + UUID.randomUUID().toString().substring(0, 8);
        BigDecimal totalAmount = productService.calculateTotal(request.items());

        Order order = new Order(orderId, request.items(), totalAmount, request.customerEmail());
        orders.put(orderId, order);

        OrderCreatedEvent event = new OrderCreatedEvent(
                orderId,
                request.items(),
                totalAmount,
                request.customerEmail(),
                request.simulateEmailFailure()
        );

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EVENTS_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_KEY,
                event
        );

        log.info("[OrderService] Order {} created (total={}) and order.created published", orderId, totalAmount);
        return order;
    }

    public Optional<Order> getOrder(String orderId) {
        return Optional.ofNullable(orders.get(orderId));
    }

    public Collection<Order> getAllOrders() {
        return orders.values();
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_PAYMENT_SUCCEEDED_QUEUE)
    public void onPaymentSucceeded(PaymentSucceededEvent event) {
        log.info("[OrderService] Payment {} succeeded for orderId={}", event.paymentId(), event.orderId());
        updateOrderStatus(
                event.orderId(),
                OrderStatus.PAID,
                "Payment " + event.paymentId() + " succeeded. Sending confirmation email..."
        );
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_EMAIL_SENT_QUEUE)
    public void onEmailSent(EmailSentEvent event) {
        log.info("[OrderService] Confirmation email sent for orderId={} to {}", event.orderId(), event.customerEmail());
        updateOrderStatus(
                event.orderId(),
                OrderStatus.COMPLETED,
                "Order confirmed! Confirmation email sent to " + event.customerEmail()
        );
    }

    public void recordEmailFailed(String orderId, String reason) {
        log.error("[OrderService] Email delivery permanently failed for orderId={}: {}", orderId, reason);
        updateOrderStatus(
                orderId,
                OrderStatus.EMAIL_FAILED_DLQ,
                "Payment succeeded, but confirmation email failed after retries and was moved to DLQ (" + reason + ")"
        );
    }

    private void updateOrderStatus(String orderId, OrderStatus status, String message) {
        Order order = orders.get(orderId);
        if (order == null) {
            log.warn("[OrderService] Received status update {} for unknown orderId={}", status, orderId);
            return;
        }
        OrderStatusEvent statusEvent = order.addStatusEvent(status, message);
        broadcaster.publish(orderId, statusEvent);
    }
}
