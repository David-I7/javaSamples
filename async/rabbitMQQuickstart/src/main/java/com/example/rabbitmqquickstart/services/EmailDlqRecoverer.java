package com.example.rabbitmqquickstart.services;

import com.example.rabbitmqquickstart.config.RabbitMQConfig;
import com.example.rabbitmqquickstart.events.PaymentSucceededEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Component;

/**
 * Invoked by Spring AMQP after all retry attempts are exhausted.
 * Records the failure on the order (notifying SSE subscribers) and then rejects the message
 * without requeueing so RabbitMQ routes it to the Dead Letter Queue (email.dlq).
 */
@Component
public class EmailDlqRecoverer implements MessageRecoverer {

    private static final Logger log = LoggerFactory.getLogger(EmailDlqRecoverer.class);

    private final MessageConverter messageConverter;
    private final OrderService orderService;

    public EmailDlqRecoverer(MessageConverter messageConverter, OrderService orderService) {
        this.messageConverter = messageConverter;
        this.orderService = orderService;
    }

    @Override
    public void recover(Message message, Throwable cause) {
        String queue = message.getMessageProperties().getConsumerQueue();
        Throwable rootCause = cause.getCause() != null ? cause.getCause() : cause;

        if (RabbitMQConfig.EMAIL_PAYMENT_SUCCEEDED_QUEUE.equals(queue)) {
            try {
                Object payload = messageConverter.fromMessage(message);
                if (payload instanceof PaymentSucceededEvent event) {
                    orderService.recordEmailFailed(event.orderId(), rootCause.getMessage());
                }
            } catch (Exception ex) {
                log.warn("Could not deserialize failed email message before routing to DLQ", ex);
            }
        }

        log.error("Retries exhausted for queue={}. Rejecting message to Dead Letter Queue.", queue, rootCause);
        throw new AmqpRejectAndDontRequeueException("Retries exhausted; routing to DLQ", cause);
    }
}
