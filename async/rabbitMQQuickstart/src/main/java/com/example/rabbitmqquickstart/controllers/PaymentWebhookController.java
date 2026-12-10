package com.example.rabbitmqquickstart.controllers;

import com.example.rabbitmqquickstart.config.RabbitMQConfig;
import com.example.rabbitmqquickstart.dto.PaymentWebhookPayload;
import com.example.rabbitmqquickstart.events.PaymentSucceededEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/webhooks")
public class PaymentWebhookController {

    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookController.class);

    private final RabbitTemplate rabbitTemplate;

    public PaymentWebhookController(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @PostMapping("/payment")
    public ResponseEntity<Void> handlePaymentWebhook(@RequestBody PaymentWebhookPayload payload) {
        log.info("[PaymentWebhook] Received payment success webhook for orderId={}, paymentId={}",
                payload.orderId(), payload.paymentId());

        PaymentSucceededEvent event = new PaymentSucceededEvent(
                payload.orderId(),
                payload.paymentId(),
                payload.amount(),
                payload.customerEmail(),
                payload.simulateEmailFailure()
        );

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EVENTS_EXCHANGE,
                RabbitMQConfig.PAYMENT_SUCCEEDED_KEY,
                event
        );

        log.info("[PaymentWebhook] Published payment.succeeded for orderId={}", payload.orderId());
        return ResponseEntity.ok().build();
    }
}
