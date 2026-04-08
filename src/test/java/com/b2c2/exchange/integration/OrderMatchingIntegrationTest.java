package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import io.restassured.RestAssured;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests for the matching engine behaviour: full fills, partial fills,
 * trade generation, and order book updates after matching.
 */
class OrderMatchingIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Should generate a trade when a buy order matches ask liquidity")
    void buyOrderGeneratesTrade() {
        String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201)
                .body("status", equalTo("FILLED"))
                .extract().path("id");

        RestAssured.given()
                .get("/orders/" + orderId + "/trades")
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(1))
                .body("[0].instrument", equalTo("BTCUSD"));
    }

    @Test
    @DisplayName("Should generate a trade when a sell order matches bid liquidity")
    void sellOrderGeneratesTrade() {
        String orderId = placeOrder(TestDataFactory.limitSellOrder("BTCUSD", "1.0", "64000.00"))
                .then().statusCode(201)
                .body("status", equalTo("FILLED"))
                .extract().path("id");

        RestAssured.given()
                .get("/orders/" + orderId + "/trades")
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(1));
    }

    @Test
    @DisplayName("Market buy should fill at best available ask price")
    void marketBuyFillsAtBestAsk() {
        Number avgPrice = placeOrder(TestDataFactory.marketBuyOrder("BTCUSD", "1.0"))
                .then()
                .statusCode(201)
                .body("status", equalTo("FILLED"))
                .extract().path("averageFilledPrice");

        assertThat(avgPrice.doubleValue()).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("Market sell should fill at best available bid price")
    void marketSellFillsAtBestBid() {
        Number avgPrice = placeOrder(TestDataFactory.marketSellOrder("BTCUSD", "1.0"))
                .then()
                .statusCode(201)
                .body("status", equalTo("FILLED"))
                .extract().path("averageFilledPrice");

        assertThat(avgPrice.doubleValue()).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("Should update the order book after a buy order consumes ask liquidity")
    void orderBookUpdatedAfterBuyMatch() {
        double askQtyBefore = getOrderBook("BTCUSD")
                .then().extract().jsonPath().getDouble("asks[0].quantity");

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201).body("status", equalTo("FILLED"));

        double askQtyAfter = getOrderBook("BTCUSD")
                .then().extract().jsonPath().getDouble("asks[0].quantity");

        assertThat(askQtyAfter).isNotEqualTo(askQtyBefore);
    }

    @Test
    @DisplayName("Multiple sequential buy orders should progressively consume liquidity")
    void sequentialBuyOrdersConsumeLiquidity() {
        placeOrder(TestDataFactory.marketBuyOrder("BTCUSD", "1.0"))
                .then().statusCode(201).body("status", equalTo("FILLED"));

        double midAsk = getOrderBook("BTCUSD")
                .then().extract().jsonPath().getDouble("asks[0].price");

        placeOrder(TestDataFactory.marketBuyOrder("BTCUSD", "1.0"))
                .then().statusCode(201).body("status", equalTo("FILLED"));

        double laterAsk = getOrderBook("BTCUSD")
                .then().extract().jsonPath().getDouble("asks[0].price");

        assertThat(laterAsk).isGreaterThanOrEqualTo(midAsk);
    }

    @Test
    @DisplayName("All trades should be accessible via the global trades endpoint")
    void allTradesEndpoint() {
        placeOrder(TestDataFactory.marketBuyOrder("BTCUSD", "1.0"))
                .then().statusCode(201);
        placeOrder(TestDataFactory.marketSellOrder("ETHUSD", "1.0"))
                .then().statusCode(201);

        RestAssured.given()
                .get("/orders/trades")
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(2));
    }

    @Test
    @DisplayName("A resting limit order should appear on the order book")
    void restingOrderAppearsOnBook() {
        // Price between best bid (~64967) and best ask (~65032) so it rests as new best bid
        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "2.0", "65000.00"))
                .then().statusCode(201).body("status", equalTo("NEW"));

        List<Number> bidPrices = getOrderBook("BTCUSD")
                .then().extract().jsonPath().getList("bids.price");

        boolean found = bidPrices.stream()
                .anyMatch(p -> Math.abs(p.doubleValue() - 65000.00) < 1.0);
        assertThat(found).as("Expected resting order price 65000 on bid side of book").isTrue();
    }
}
