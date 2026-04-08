package com.b2c2.exchange.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Predicate;

/**
 * Thin wrapper around Spring's {@link StandardWebSocketClient} that collects
 * received messages for assertion in integration tests. Provides blocking helpers
 * to wait for specific message types without arbitrary sleep calls.
 */
public class WebSocketTestClient extends TextWebSocketHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final BlockingQueue<JsonNode> messages = new LinkedBlockingQueue<>();
    private final CompletableFuture<WebSocketSession> sessionFuture = new CompletableFuture<>();
    private volatile WebSocketSession session;

    public void connect(String url) throws Exception {
        StandardWebSocketClient client = new StandardWebSocketClient();
        session = client.execute(this, new WebSocketHttpHeaders(), URI.create(url)).get(5, TimeUnit.SECONDS);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        this.session = session;
        sessionFuture.complete(session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        JsonNode node = objectMapper.readTree(message.getPayload());
        messages.offer(node);
    }

    public void send(Object payload) throws Exception {
        String json = objectMapper.writeValueAsString(payload);
        session.sendMessage(new TextMessage(json));
    }

    public JsonNode waitForMessage(long timeout, TimeUnit unit) throws InterruptedException {
        return messages.poll(timeout, unit);
    }

    public JsonNode waitForMessageOfType(String type, long timeoutMs) throws InterruptedException {
        return waitForMessage(msg -> type.equals(msg.path("type").asText()), timeoutMs);
    }

    public JsonNode waitForMessage(Predicate<JsonNode> predicate, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) break;
            JsonNode msg = messages.poll(remaining, TimeUnit.MILLISECONDS);
            if (msg != null && predicate.test(msg)) {
                return msg;
            }
        }
        return null;
    }

    public List<JsonNode> drainMessages() {
        List<JsonNode> drained = new java.util.ArrayList<>();
        messages.drainTo(drained);
        return drained;
    }

    public void clearMessages() {
        messages.clear();
    }

    public void disconnect() throws Exception {
        if (session != null && session.isOpen()) {
            session.close();
        }
    }

    public boolean isConnected() {
        return session != null && session.isOpen();
    }
}
