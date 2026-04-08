package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * Edge-case and validation tests applying risk-based analysis to a trading
 * context: malformed requests, boundary values, unknown instruments, and
 * protocol-level error handling.
 */
class EdgeCaseIntegrationTest extends BaseIntegrationTest {

    @Nested
    @DisplayName("Input Validation")
    class InputValidation {

        @Test
        @DisplayName("Should reject order with missing instrument")
        void missingInstrument() {
            Map<String, Object> order = new HashMap<>();
            order.put("side", "BUY");
            order.put("type", "LIMIT");
            order.put("quantity", 1.0);
            order.put("price", 60000.0);

            given().contentType(ContentType.JSON).body(order)
                    .post("/orders")
                    .then()
                    .statusCode(400)
                    .body("error", equalTo("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("Should reject order with missing side")
        void missingSide() {
            Map<String, Object> order = new HashMap<>();
            order.put("instrument", "BTCUSD");
            order.put("type", "LIMIT");
            order.put("quantity", 1.0);
            order.put("price", 60000.0);

            given().contentType(ContentType.JSON).body(order)
                    .post("/orders")
                    .then()
                    .statusCode(400);
        }

        @Test
        @DisplayName("Should reject order with missing quantity")
        void missingQuantity() {
            Map<String, Object> order = new HashMap<>();
            order.put("instrument", "BTCUSD");
            order.put("side", "BUY");
            order.put("type", "LIMIT");
            order.put("price", 60000.0);

            given().contentType(ContentType.JSON).body(order)
                    .post("/orders")
                    .then()
                    .statusCode(400);
        }

        @Test
        @DisplayName("Should reject LIMIT order without price")
        void limitOrderWithoutPrice() {
            Map<String, Object> order = new HashMap<>();
            order.put("instrument", "BTCUSD");
            order.put("side", "BUY");
            order.put("type", "LIMIT");
            order.put("quantity", 1.0);

            given().contentType(ContentType.JSON).body(order)
                    .post("/orders")
                    .then()
                    .statusCode(400)
                    .body("error", equalTo("INVALID_ORDER"));
        }

        @Test
        @DisplayName("Should reject order with unknown instrument")
        void unknownInstrument() {
            placeOrder(TestDataFactory.limitBuyOrder("XYZABC", "1.0", "100.00"))
                    .then()
                    .statusCode(400)
                    .body("error", equalTo("INVALID_ORDER"))
                    .body("message", containsString("Unknown instrument"));
        }

        @Test
        @DisplayName("Should reject order with zero quantity")
        void zeroQuantity() {
            Map<String, Object> order = new HashMap<>();
            order.put("instrument", "BTCUSD");
            order.put("side", "BUY");
            order.put("type", "LIMIT");
            order.put("quantity", 0);
            order.put("price", 60000.0);

            given().contentType(ContentType.JSON).body(order)
                    .post("/orders")
                    .then()
                    .statusCode(400);
        }

        @Test
        @DisplayName("Should reject order with negative price")
        void negativePrice() {
            Map<String, Object> order = new HashMap<>();
            order.put("instrument", "BTCUSD");
            order.put("side", "BUY");
            order.put("type", "LIMIT");
            order.put("quantity", 1.0);
            order.put("price", -100.0);

            given().contentType(ContentType.JSON).body(order)
                    .post("/orders")
                    .then()
                    .statusCode(400);
        }
    }

    @Nested
    @DisplayName("Instrument Boundary Validation")
    class InstrumentBoundaries {

        @Test
        @DisplayName("Should reject order below minimum quantity")
        void belowMinQuantity() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.00001", "60000.00"))
                    .then()
                    .statusCode(400)
                    .body("error", equalTo("INVALID_ORDER"))
                    .body("message", containsString("below minimum"));
        }

        @Test
        @DisplayName("Should reject order above maximum quantity")
        void aboveMaxQuantity() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "999", "60000.00"))
                    .then()
                    .statusCode(400)
                    .body("error", anyOf(equalTo("INVALID_ORDER"), equalTo("INSUFFICIENT_BALANCE")));
        }

        @Test
        @DisplayName("Should accept order at minimum quantity")
        void atMinQuantity() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.0001", "60000.00"))
                    .then()
                    .statusCode(201);
        }
    }

    @Nested
    @DisplayName("Order Book Edge Cases")
    class OrderBookEdgeCases {

        @Test
        @DisplayName("Should return empty order book for unknown instrument")
        void emptyBookForUnknownInstrument() {
            getOrderBook("XYZABC")
                    .then()
                    .statusCode(200)
                    .body("bids", empty())
                    .body("asks", empty());
        }

        @Test
        @DisplayName("Should handle retrieving order book for all configured instruments")
        void allInstrumentsHaveOrderBooks() {
            for (String instrument : java.util.List.of("BTCUSD", "ETHUSD", "ETHBTC")) {
                getOrderBook(instrument)
                        .then()
                        .statusCode(200)
                        .body("instrument", equalTo(instrument))
                        .body("bids", not(empty()))
                        .body("asks", not(empty()));
            }
        }

        @Test
        @DisplayName("Order book should have bids sorted descending by price")
        void bidsSortedDescending() {
            java.util.List<Float> bidPrices = getOrderBook("BTCUSD")
                    .then().extract().path("bids.price");

            for (int i = 0; i < bidPrices.size() - 1; i++) {
                assert bidPrices.get(i) >= bidPrices.get(i + 1) :
                        "Bids should be sorted descending";
            }
        }

        @Test
        @DisplayName("Order book should have asks sorted ascending by price")
        void asksSortedAscending() {
            java.util.List<Float> askPrices = getOrderBook("BTCUSD")
                    .then().extract().path("asks.price");

            for (int i = 0; i < askPrices.size() - 1; i++) {
                assert askPrices.get(i) <= askPrices.get(i + 1) :
                        "Asks should be sorted ascending";
            }
        }

        @Test
        @DisplayName("Best bid should be strictly less than best ask (no crossed book)")
        void noCrossedBook() {
            float bestBid = getOrderBook("BTCUSD")
                    .then().extract().path("bids[0].price");
            float bestAsk = getOrderBook("BTCUSD")
                    .then().extract().path("asks[0].price");

            assert bestBid < bestAsk : "Best bid must be below best ask";
        }
    }

    @Nested
    @DisplayName("Instruments Endpoint")
    class InstrumentsEndpoint {

        @Test
        @DisplayName("Should return all configured trading instruments")
        void listInstruments() {
            getInstruments()
                    .then()
                    .statusCode(200)
                    .body("size()", equalTo(3))
                    .body("name", hasItems("BTCUSD", "ETHUSD", "ETHBTC"));
        }

        @Test
        @DisplayName("Instruments should include currency pair metadata")
        void instrumentMetadata() {
            getInstruments()
                    .then()
                    .statusCode(200)
                    .body("[0].baseCurrency", notNullValue())
                    .body("[0].quoteCurrency", notNullValue())
                    .body("[0].minQuantity", notNullValue())
                    .body("[0].maxQuantity", notNullValue());
        }
    }

    @Nested
    @DisplayName("Deposit Validation")
    class DepositValidation {

        @Test
        @DisplayName("Should reject deposit with zero amount")
        void zeroDeposit() {
            Map<String, Object> req = new HashMap<>();
            req.put("currency", "USD");
            req.put("amount", 0);

            given().contentType(ContentType.JSON).body(req)
                    .post("/balances/deposit")
                    .then()
                    .statusCode(400);
        }

        @Test
        @DisplayName("Should reject deposit with missing currency")
        void missingCurrency() {
            Map<String, Object> req = new HashMap<>();
            req.put("amount", 100);

            given().contentType(ContentType.JSON).body(req)
                    .post("/balances/deposit")
                    .then()
                    .statusCode(400);
        }
    }

    @Nested
    @DisplayName("State Reset")
    class StateReset {

        @Test
        @DisplayName("Admin reset should clear all orders and restore balances")
        void resetClearsState() {
            placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"));

            resetExchange();

            RestAssured.given()
                    .get("/orders")
                    .then()
                    .statusCode(200)
                    .body("size()", equalTo(0));
        }
    }
}
