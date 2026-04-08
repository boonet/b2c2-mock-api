package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import com.b2c2.exchange.support.WebSocketTestClient;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the order-updates WebSocket endpoint. Verifies that order lifecycle
 * events (NEW, FILLED, CANCELLED) are broadcast in real time to connected clients.
 */
class OrderUpdateWebSocketIntegrationTest extends BaseIntegrationTest {

    private WebSocketTestClient wsClient;

    @BeforeEach
    void connectWebSocket() throws Exception {
        wsClient = new WebSocketTestClient();
        wsClient.connect(wsUrl("/ws/order-updates"));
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
    @DisplayName("Should receive order_update when a new order is placed")
    void receivesNewOrderUpdate() throws Exception {
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201);

        JsonNode update = wsClient.waitForMessageOfType("order_update", 5000);
        assertThat(update).isNotNull();
        assertThat(update.path("data").path("instrument").asText()).isEqualTo("BTCUSD");
        assertThat(update.path("data").path("side").asText()).isEqualTo("BUY");
    }

    @Test
    @DisplayName("Should receive multiple updates for a filled order (NEW then FILLED)")
    void receivesMultipleUpdatesForFilledOrder() throws Exception {
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201).body("status", org.hamcrest.Matchers.equalTo("FILLED"));

        // First update: NEW status
        JsonNode firstUpdate = wsClient.waitForMessageOfType("order_update", 5000);
        assertThat(firstUpdate).isNotNull();

        // Second update: FILLED status
        JsonNode secondUpdate = wsClient.waitForMessageOfType("order_update", 5000);
        assertThat(secondUpdate).isNotNull();

        // One should be NEW and one FILLED (ordering may vary based on race)
        String status1 = firstUpdate.path("data").path("status").asText();
        String status2 = secondUpdate.path("data").path("status").asText();
        assertThat(java.util.Set.of(status1, status2)).contains("NEW", "FILLED");
    }

    @Test
    @DisplayName("Should receive CANCELLED status update on order cancellation")
    void receivesCancelledUpdate() throws Exception {
        String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201).extract().path("id");

        wsClient.clearMessages();

        cancelOrder(orderId).then().statusCode(200);

        JsonNode update = wsClient.waitForMessageOfType("order_update", 5000);
        assertThat(update).isNotNull();
        assertThat(update.path("data").path("status").asText()).isEqualTo("CANCELLED");
        assertThat(update.path("data").path("orderId").asText()).isEqualTo(orderId);
    }

    @Test
    @DisplayName("Should include correct order details in update messages")
    void updateContainsOrderDetails() throws Exception {
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "2.5", "60000.00"))
                .then().statusCode(201);

        JsonNode update = wsClient.waitForMessageOfType("order_update", 5000);
        assertThat(update).isNotNull();

        JsonNode data = update.path("data");
        assertThat(data.path("instrument").asText()).isEqualTo("BTCUSD");
        assertThat(data.path("side").asText()).isEqualTo("BUY");
        assertThat(data.path("type").asText()).isEqualTo("LIMIT");
        assertThat(data.path("quantity").asText()).isEqualTo("2.5");
    }

    @Test
    @DisplayName("Should receive updates for orders across different instruments")
    void updatesAcrossInstruments() throws Exception {
        wsClient.clearMessages();

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.5", "60000.00"))
                .then().statusCode(201);
        placeOrder(TestDataFactory.limitSellOrder("ETHUSD", "1.0", "5000.00"))
                .then().statusCode(201);

        JsonNode update1 = wsClient.waitForMessageOfType("order_update", 5000);
        JsonNode update2 = wsClient.waitForMessageOfType("order_update", 5000);

        assertThat(update1).isNotNull();
        assertThat(update2).isNotNull();
    }
}
