package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;

/**
 * Tests covering the order placement REST endpoint, including validation,
 * various order types, and the immediate response contract.
 */
class OrderPlacementIntegrationTest extends BaseIntegrationTest {

    @Nested
    @DisplayName("Limit Orders")
    class LimitOrders {

        @Test
        @DisplayName("Should place a limit buy order and return 201 with order details")
        void placeLimitBuyOrder() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.5", "60000.00"))
                    .then()
                    .statusCode(201)
                    .body("id", notNullValue())
                    .body("instrument", equalTo("BTCUSD"))
                    .body("side", equalTo("BUY"))
                    .body("type", equalTo("LIMIT"))
                    .body("quantity", notNullValue())
                    .body("price", notNullValue())
                    .body("status", anyOf(equalTo("NEW"), equalTo("FILLED"), equalTo("PARTIALLY_FILLED")));
        }

        @Test
        @DisplayName("Should place a limit sell order and return 201")
        void placeLimitSellOrder() {
            placeOrder(TestDataFactory.limitSellOrder("ETHUSD", "2.0", "5000.00"))
                    .then()
                    .statusCode(201)
                    .body("id", notNullValue())
                    .body("instrument", equalTo("ETHUSD"))
                    .body("side", equalTo("SELL"))
                    .body("type", equalTo("LIMIT"))
                    .body("status", anyOf(equalTo("NEW"), equalTo("FILLED"), equalTo("PARTIALLY_FILLED")));
        }

        @Test
        @DisplayName("Should preserve client order ID when provided")
        void preserveClientOrderId() {
            placeOrder(TestDataFactory.limitBuyOrderWithClientId("BTCUSD", "0.1", "60000.00", "my-order-001"))
                    .then()
                    .statusCode(201)
                    .body("clientOrderId", equalTo("my-order-001"));
        }

        @Test
        @DisplayName("Should execute a limit buy order when price crosses the spread")
        void limitBuyOrderMatchesWhenPriceCrossesSpread() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                    .then()
                    .statusCode(201)
                    .body("status", equalTo("FILLED"))
                    .body("filledQuantity", notNullValue());
        }

        @Test
        @DisplayName("Should rest a limit buy order on the book when price is below best ask")
        void limitBuyOrderRestsWhenBelowBestAsk() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                    .then()
                    .statusCode(201)
                    .body("status", equalTo("NEW"));
        }
    }

    @Nested
    @DisplayName("Market Orders")
    class MarketOrders {

        @Test
        @DisplayName("Should execute a market buy order immediately at best ask")
        void marketBuyOrderExecutesImmediately() {
            Number avgPrice = placeOrder(TestDataFactory.marketBuyOrder("BTCUSD", "1.0"))
                    .then()
                    .statusCode(201)
                    .body("status", equalTo("FILLED"))
                    .extract().path("averageFilledPrice");

            assert avgPrice.doubleValue() > 0 : "Average filled price should be positive";
        }

        @Test
        @DisplayName("Should execute a market sell order immediately at best bid")
        void marketSellOrderExecutesImmediately() {
            placeOrder(TestDataFactory.marketSellOrder("ETHUSD", "1.0"))
                    .then()
                    .statusCode(201)
                    .body("status", equalTo("FILLED"));
        }
    }

    @Nested
    @DisplayName("Order Retrieval")
    class OrderRetrieval {

        @Test
        @DisplayName("Should retrieve a placed order by ID")
        void retrieveOrderById() {
            String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.5", "60000.00"))
                    .then().statusCode(201)
                    .extract().path("id");

            getOrder(orderId)
                    .then()
                    .statusCode(200)
                    .body("id", equalTo(orderId))
                    .body("instrument", equalTo("BTCUSD"));
        }

        @Test
        @DisplayName("Should return 404 for non-existent order ID")
        void nonExistentOrderReturns404() {
            getOrder("00000000-0000-0000-0000-000000000000")
                    .then()
                    .statusCode(404)
                    .body("error", equalTo("ORDER_NOT_FOUND"));
        }

        @Test
        @DisplayName("Should list all placed orders")
        void listAllOrders() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.5", "60000.00"));
            placeOrder(TestDataFactory.limitSellOrder("ETHUSD", "1.0", "5000.00"));

            io.restassured.RestAssured.given()
                    .get("/orders")
                    .then()
                    .statusCode(200)
                    .body("size()", equalTo(2));
        }

        @Test
        @DisplayName("Should filter orders by instrument")
        void filterOrdersByInstrument() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.5", "60000.00"));
            placeOrder(TestDataFactory.limitSellOrder("ETHUSD", "1.0", "5000.00"));

            io.restassured.RestAssured.given()
                    .queryParam("instrument", "BTCUSD")
                    .get("/orders")
                    .then()
                    .statusCode(200)
                    .body("size()", equalTo(1))
                    .body("[0].instrument", equalTo("BTCUSD"));
        }
    }
}
