package com.example.rabbitmqquickstart.services;

import com.example.rabbitmqquickstart.config.RabbitMQConfig;
import com.example.rabbitmqquickstart.events.EmailSentEvent;
import com.example.rabbitmqquickstart.events.PaymentSucceededEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final RabbitTemplate rabbitTemplate;

    public EmailService(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(queues = RabbitMQConfig.EMAIL_PAYMENT_SUCCEEDED_QUEUE)
    public void onPaymentSucceeded(PaymentSucceededEvent event) {
        log.info("[EmailService] Attempting to send confirmation email for orderId={} to {}",
                event.orderId(), event.customerEmail());

        if (event.simulateEmailFailure() || event.customerEmail().toLowerCase().contains("fail")) {
            log.warn("[EmailService] Simulated SMTP failure for orderId={}! Triggering retry...", event.orderId());
            throw new RuntimeException("Simulated SMTP failure for order " + event.orderId());
        }

        // Simulate email delivery
        EmailSentEvent emailSentEvent = new EmailSentEvent(
                event.orderId(),
                event.customerEmail(),
                Instant.now()
        );

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EVENTS_EXCHANGE,
                RabbitMQConfig.EMAIL_SENT_KEY,
                emailSentEvent
        );

        log.info("[EmailService] Confirmation email sent and email.sent published for orderId={}", event.orderId());
    }
}
