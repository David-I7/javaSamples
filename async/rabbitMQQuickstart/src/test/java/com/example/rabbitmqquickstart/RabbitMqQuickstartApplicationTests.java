package com.example.rabbitmqquickstart;

import com.example.rabbitmqquickstart.config.RabbitMQConfig;
import com.example.rabbitmqquickstart.dto.OrderRequest;
import com.example.rabbitmqquickstart.dto.OrderRequestItem;
import com.example.rabbitmqquickstart.model.Order;
import com.example.rabbitmqquickstart.model.OrderStatus;
import com.example.rabbitmqquickstart.services.OrderService;
import com.example.rabbitmqquickstart.services.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = {
                "server.port=18089",
                "spring.rabbitmq.listener.simple.retry.initial-interval=200ms",
                "spring.rabbitmq.listener.simple.retry.multiplier=1.0"
        }
)
class RabbitMqQuickstartApplicationTests {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductService productService;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Test
    void outOfStockOrderIsRejectedImmediately() {
        OrderRequest request = new OrderRequest(
                List.of(new OrderRequestItem(3L, 99)),
                "buyer@example.com",
                false
        );

        assertThatThrownBy(() -> orderService.placeOrder(request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void happyPathOrderCompletesAndDecrementsStock() throws InterruptedException {
        int initialStock = productService.getStock(1L);

        Order created = orderService.placeOrder(new OrderRequest(
                List.of(new OrderRequestItem(1L, 1)),
                "happy@example.com",
                false
        ));
        assertThat(created.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);

        Order completed = awaitStatus(created.getOrderId(), OrderStatus.COMPLETED, Duration.ofSeconds(10));
        assertThat(completed.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(completed.getHistory())
                .extracting(e -> e.status())
                .containsExactly(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID, OrderStatus.COMPLETED);
        assertThat(productService.getStock(1L)).isEqualTo(initialStock - 1);
    }

    @Test
    void failingEmailRetriesAndRoutesToDeadLetterQueue() throws InterruptedException {
        // Drain any stale messages in email.dlq before testing
        while (rabbitTemplate.receive(RabbitMQConfig.EMAIL_DLQ, 100) != null) {
            // drain
        }

        Order created = orderService.placeOrder(new OrderRequest(
                List.of(new OrderRequestItem(2L, 1)),
                "fail@example.com",
                true
        ));

        Order failed = awaitStatus(created.getOrderId(), OrderStatus.EMAIL_FAILED_DLQ, Duration.ofSeconds(10));
        assertThat(failed.getStatus()).isEqualTo(OrderStatus.EMAIL_FAILED_DLQ);

        Message dlqMessage = rabbitTemplate.receive(RabbitMQConfig.EMAIL_DLQ, 5000);
        assertThat(dlqMessage).isNotNull();
        assertThat(new String(dlqMessage.getBody())).contains(created.getOrderId());
    }

    private Order awaitStatus(String orderId, OrderStatus expected, Duration timeout) throws InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            Order order = orderService.getOrder(orderId).orElseThrow();
            if (order.getStatus() == expected) {
                return order;
            }
            Thread.sleep(100);
        }
        return orderService.getOrder(orderId).orElseThrow();
    }
}
