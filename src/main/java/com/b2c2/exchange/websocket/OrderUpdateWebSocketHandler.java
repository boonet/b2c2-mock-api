package com.b2c2.exchange.websocket;

import com.b2c2.exchange.model.Order;
import com.b2c2.exchange.model.ws.WebSocketMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class OrderUpdateWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(OrderUpdateWebSocketHandler.class);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Set<WebSocketSession> sessions = new CopyOnWriteArraySet<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        log.debug("Order update WebSocket connected: {}", session.getId());
        sendMessage(session, new WebSocketMessage("connected",
                Map.of("sessionId", session.getId())));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        log.debug("Order update WebSocket disconnected: {}", session.getId());
    }

    public void broadcastOrderUpdate(Order order) {
        WebSocketMessage msg = new WebSocketMessage("order_update", Map.of(
                "orderId", order.getId().toString(),
                "clientOrderId", order.getClientOrderId() != null ? order.getClientOrderId() : "",
                "instrument", order.getInstrument(),
                "side", order.getSide().name(),
                "type", order.getType().name(),
                "status", order.getStatus().name(),
                "quantity", order.getQuantity().toPlainString(),
                "filledQuantity", order.getFilledQuantity().toPlainString(),
                "price", order.getPrice() != null ? order.getPrice().toPlainString() : "",
                "averageFilledPrice", order.getAverageFilledPrice().toPlainString()
        ));

        for (WebSocketSession session : sessions) {
            if (session.isOpen()) {
                sendMessage(session, msg);
            }
        }
    }

    private void sendMessage(WebSocketSession session, WebSocketMessage message) {
        try {
            objectMapper.findAndRegisterModules();
            String json = objectMapper.writeValueAsString(message);
            session.sendMessage(new TextMessage(json));
        } catch (IOException e) {
            log.error("Failed to send order update to {}: {}", session.getId(), e.getMessage());
        }
    }

    public int getActiveSessionCount() {
        return sessions.size();
    }
}
