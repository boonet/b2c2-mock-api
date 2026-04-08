package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import com.b2c2.exchange.support.WebSocketTestClient;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the market data WebSocket endpoint. Verifies connection lifecycle,
 * subscription management, and real-time order book update delivery.
 */
class MarketDataWebSocketIntegrationTest extends BaseIntegrationTest {

    private WebSocketTestClient wsClient;

    @BeforeEach
    void connectWebSocket() throws Exception {
        wsClient = new WebSocketTestClient();
        wsClient.connect(wsUrl("/ws/market-data"));
        JsonNode connected = wsClient.waitForMessageOfType("connected", 3000);
        assertThat(connected).isNotNull();
    }

    @AfterEach
    void disconnectWebSocket() throws Exception {
        if (wsClient != null) {
            wsClient.disconnect();
        }
    }

    @Test
    @DisplayName("Should receive a 'connected' message upon WebSocket connection")
    void receivesConnectedMessage() {
        assertThat(wsClient.isConnected()).isTrue();
    }

    @Test
    @DisplayName("Should confirm subscription after sending subscribe request")
    void subscriptionConfirmed() throws Exception {
        wsClient.send(Map.of("action", "subscribe", "instruments", java.util.List.of("BTCUSD")));

        JsonNode subscribed = wsClient.waitForMessageOfType("subscribed", 3000);
        assertThat(subscribed).isNotNull();
        assertThat(subscribed.path("data").path("instruments").get(0).asText()).isEqualTo("BTCUSD");
    }

    @Test
    @DisplayName("Should receive order book update when a trade occurs on subscribed instrument")
    void receivesOrderBookUpdateOnTrade() throws Exception {
        wsClient.send(Map.of("action", "subscribe", "instruments", java.util.List.of("BTCUSD")));
        wsClient.waitForMessageOfType("subscribed", 3000);
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201).body("status", org.hamcrest.Matchers.equalTo("FILLED"));

        JsonNode update = wsClient.waitForMessageOfType("orderbook_update", 5000);
        assertThat(update).isNotNull();
        assertThat(update.path("data").path("instrument").asText()).isEqualTo("BTCUSD");
        assertThat(update.path("data").path("bids")).isNotNull();
        assertThat(update.path("data").path("asks")).isNotNull();
    }

    @Test
    @DisplayName("Should NOT receive updates for instruments not subscribed to")
    void noUpdatesForUnsubscribedInstruments() throws Exception {
        wsClient.send(Map.of("action", "subscribe", "instruments", java.util.List.of("ETHUSD")));
        wsClient.waitForMessageOfType("subscribed", 3000);
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201);

        JsonNode update = wsClient.waitForMessageOfType("orderbook_update", 2000);
        assertThat(update).isNull();
    }

    @Test
    @DisplayName("Should receive updates when subscribed to multiple instruments")
    void multipleInstrumentSubscription() throws Exception {
        wsClient.send(Map.of("action", "subscribe",
                "instruments", java.util.List.of("BTCUSD", "ETHUSD")));
        wsClient.waitForMessageOfType("subscribed", 3000);
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201);

        JsonNode update = wsClient.waitForMessageOfType("orderbook_update", 5000);
        assertThat(update).isNotNull();
        assertThat(update.path("data").path("instrument").asText()).isEqualTo("BTCUSD");
    }

    @Test
    @DisplayName("Should stop receiving updates after unsubscribe")
    void unsubscribeStopsUpdates() throws Exception {
        wsClient.send(Map.of("action", "subscribe", "instruments", java.util.List.of("BTCUSD")));
        wsClient.waitForMessageOfType("subscribed", 3000);

        wsClient.send(Map.of("action", "unsubscribe", "instruments", java.util.List.of("BTCUSD")));
        wsClient.waitForMessageOfType("unsubscribed", 3000);
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201);

        JsonNode update = wsClient.waitForMessageOfType("orderbook_update", 2000);
        assertThat(update).isNull();
    }

    @Test
    @DisplayName("Should receive order book update when an order is cancelled")
    void receivesUpdateOnCancellation() throws Exception {
        wsClient.send(Map.of("action", "subscribe", "instruments", java.util.List.of("BTCUSD")));
        wsClient.waitForMessageOfType("subscribed", 3000);
        wsClient.clearMessages();

        String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201).extract().path("id");

        cancelOrder(orderId).then().statusCode(200);

        JsonNode update = wsClient.waitForMessageOfType("orderbook_update", 5000);
        assertThat(update).isNotNull();
    }
}
