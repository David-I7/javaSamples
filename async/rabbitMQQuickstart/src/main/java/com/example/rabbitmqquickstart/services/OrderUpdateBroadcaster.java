package com.example.rabbitmqquickstart.services;

import com.example.rabbitmqquickstart.model.Order;
import com.example.rabbitmqquickstart.model.OrderStatus;
import com.example.rabbitmqquickstart.model.OrderStatusEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class OrderUpdateBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(OrderUpdateBroadcaster.class);
    private static final long SSE_TIMEOUT_MS = 5 * 60 * 1000L; // 5 minutes

    private final Map<String, List<SseEmitter>> emittersByOrderId = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Order order) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        String orderId = order.getOrderId();

        emittersByOrderId.computeIfAbsent(orderId, id -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> removeEmitter(orderId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        // Replay existing history so late subscribers see what already happened
        try {
            for (OrderStatusEvent event : order.getHistory()) {
                emitter.send(SseEmitter.event()
                        .name("order-status")
                        .data(event));
            }
            if (isTerminal(order.getStatus())) {
                emitter.complete();
            }
        } catch (IOException e) {
            cleanup.run();
        }

        return emitter;
    }

    public void publish(String orderId, OrderStatusEvent event) {
        List<SseEmitter> emitters = emittersByOrderId.get(orderId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("order-status")
                        .data(event));
                if (isTerminal(event.status())) {
                    emitter.complete();
                }
            } catch (IOException e) {
                log.debug("Removing disconnected SSE subscriber for orderId={}", orderId);
                removeEmitter(orderId, emitter);
            }
        }
    }

    private void removeEmitter(String orderId, SseEmitter emitter) {
        List<SseEmitter> emitters = emittersByOrderId.get(orderId);
        if (emitters != null) {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                emittersByOrderId.remove(orderId);
            }
        }
    }

    private boolean isTerminal(OrderStatus status) {
        return status == OrderStatus.COMPLETED || status == OrderStatus.EMAIL_FAILED_DLQ;
    }
}
