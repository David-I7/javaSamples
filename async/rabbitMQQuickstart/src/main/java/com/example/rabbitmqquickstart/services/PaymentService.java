package com.example.rabbitmqquickstart.services;

import com.example.rabbitmqquickstart.config.RabbitMQConfig;
import com.example.rabbitmqquickstart.dto.PaymentWebhookPayload;
import com.example.rabbitmqquickstart.events.OrderCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final RestClient restClient;
    private final String webhookUrl;

    public PaymentService(
            RestClient restClient,
            @Value("${app.webhook.payment-url}") String webhookUrl
    ) {
        this.restClient = restClient;
        this.webhookUrl = webhookUrl;
    }

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_ORDER_CREATED_QUEUE)
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("[PaymentService] Processing payment for orderId={}, amount={}", event.orderId(), event.totalAmount());

        // Simulate external payment gateway processing time
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }

        String paymentId = "pay_" + UUID.randomUUID().toString().substring(0, 8);
        PaymentWebhookPayload payload = new PaymentWebhookPayload(
                event.orderId(),
                paymentId,
                event.totalAmount(),
                event.customerEmail(),
                event.simulateEmailFailure()
        );

        log.info("[PaymentService] Payment {} succeeded for orderId={}. Calling webhook {}",
                paymentId, event.orderId(), webhookUrl);

        restClient.post()
                .uri(webhookUrl)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }
}
