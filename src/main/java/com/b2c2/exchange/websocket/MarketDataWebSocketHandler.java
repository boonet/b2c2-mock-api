package com.b2c2.exchange.websocket;

import com.b2c2.exchange.model.OrderBook;
import com.b2c2.exchange.model.ws.SubscribeRequest;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class MarketDataWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(MarketDataWebSocketHandler.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final Set<WebSocketSession> sessions = new CopyOnWriteArraySet<>();
    private final ConcurrentHashMap<String, Set<String>> subscriptions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        log.debug("Market data WebSocket connected: {}", session.getId());
        sendMessage(session, new WebSocketMessage("connected",
                java.util.Map.of("sessionId", session.getId())));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        SubscribeRequest request = objectMapper.readValue(message.getPayload(), SubscribeRequest.class);

        if ("subscribe".equals(request.getAction())) {
            for (String instrument : request.getInstruments()) {
                subscriptions.computeIfAbsent(instrument, k -> new CopyOnWriteArraySet<>())
                        .add(session.getId());
            }
            sendMessage(session, new WebSocketMessage("subscribed",
                    java.util.Map.of("instruments", request.getInstruments())));
            log.debug("Session {} subscribed to: {}", session.getId(), request.getInstruments());
        } else if ("unsubscribe".equals(request.getAction())) {
            for (String instrument : request.getInstruments()) {
                Set<String> subs = subscriptions.get(instrument);
                if (subs != null) subs.remove(session.getId());
            }
            sendMessage(session, new WebSocketMessage("unsubscribed",
                    java.util.Map.of("instruments", request.getInstruments())));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        subscriptions.values().forEach(subs -> subs.remove(session.getId()));
        log.debug("Market data WebSocket disconnected: {}", session.getId());
    }

    public void broadcastOrderBookUpdate(String instrument, OrderBook orderBook) {
        Set<String> subs = subscriptions.get(instrument);
        if (subs == null || subs.isEmpty()) return;

        WebSocketMessage msg = new WebSocketMessage("orderbook_update", orderBook);
        for (WebSocketSession session : sessions) {
            if (session.isOpen() && subs.contains(session.getId())) {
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
            log.error("Failed to send WebSocket message to {}: {}", session.getId(), e.getMessage());
        }
    }

    public int getActiveSessionCount() {
        return sessions.size();
    }
}
