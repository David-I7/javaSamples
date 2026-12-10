package com.example.rabbitmqquickstart.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RabbitMQConfig {

    // Main topic exchange for domain events
    public static final String EVENTS_EXCHANGE = "events.exchange";

    // Dead Letter Exchange & Queue for failed email deliveries
    public static final String DLX_EXCHANGE = "events.dlx";
    public static final String EMAIL_DLQ = "email.dlq";
    public static final String EMAIL_DLQ_ROUTING_KEY = "email.dlq";

    // Routing keys (event names)
    public static final String ORDER_CREATED_KEY = "order.created";
    public static final String PAYMENT_SUCCEEDED_KEY = "payment.succeeded";
    public static final String EMAIL_SENT_KEY = "email.sent";

    // Queues (one per consumer service so multiple services can react to the same event)
    public static final String INVENTORY_ORDER_CREATED_QUEUE = "inventory.order-created.queue";
    public static final String PAYMENT_ORDER_CREATED_QUEUE = "payment.order-created.queue";
    public static final String ORDER_PAYMENT_SUCCEEDED_QUEUE = "order.payment-succeeded.queue";
    public static final String EMAIL_PAYMENT_SUCCEEDED_QUEUE = "email.payment-succeeded.queue";
    public static final String ORDER_EMAIL_SENT_QUEUE = "order.email-sent.queue";

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE);
    }

    // --- Queues ---

    @Bean
    public Queue inventoryOrderCreatedQueue() {
        return QueueBuilder.durable(INVENTORY_ORDER_CREATED_QUEUE).build();
    }

    @Bean
    public Queue paymentOrderCreatedQueue() {
        return QueueBuilder.durable(PAYMENT_ORDER_CREATED_QUEUE).build();
    }

    @Bean
    public Queue orderPaymentSucceededQueue() {
        return QueueBuilder.durable(ORDER_PAYMENT_SUCCEEDED_QUEUE).build();
    }

    @Bean
    public Queue emailPaymentSucceededQueue() {
        return QueueBuilder.durable(EMAIL_PAYMENT_SUCCEEDED_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", EMAIL_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue orderEmailSentQueue() {
        return QueueBuilder.durable(ORDER_EMAIL_SENT_QUEUE).build();
    }

    @Bean
    public Queue emailDeadLetterQueue() {
        return QueueBuilder.durable(EMAIL_DLQ).build();
    }

    // --- Bindings ---

    @Bean
    public Binding inventoryOrderCreatedBinding(Queue inventoryOrderCreatedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(inventoryOrderCreatedQueue)
                .to(eventsExchange)
                .with(ORDER_CREATED_KEY);
    }

    @Bean
    public Binding paymentOrderCreatedBinding(Queue paymentOrderCreatedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(paymentOrderCreatedQueue)
                .to(eventsExchange)
                .with(ORDER_CREATED_KEY);
    }

    @Bean
    public Binding orderPaymentSucceededBinding(Queue orderPaymentSucceededQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(orderPaymentSucceededQueue)
                .to(eventsExchange)
                .with(PAYMENT_SUCCEEDED_KEY);
    }

    @Bean
    public Binding emailPaymentSucceededBinding(Queue emailPaymentSucceededQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(emailPaymentSucceededQueue)
                .to(eventsExchange)
                .with(PAYMENT_SUCCEEDED_KEY);
    }

    @Bean
    public Binding orderEmailSentBinding(Queue orderEmailSentQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(orderEmailSentQueue)
                .to(eventsExchange)
                .with(EMAIL_SENT_KEY);
    }

    @Bean
    public Binding emailDeadLetterBinding(Queue emailDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(emailDeadLetterQueue)
                .to(deadLetterExchange)
                .with(EMAIL_DLQ_ROUTING_KEY);
    }

    // --- Serialization & HTTP Client ---

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RestClient restClient() {
        return RestClient.create();
    }
}
