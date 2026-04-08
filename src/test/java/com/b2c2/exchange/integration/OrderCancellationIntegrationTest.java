package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests for order cancellation including state transitions, balance release,
 * and edge cases around cancelling already-terminal orders.
 */
class OrderCancellationIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Should cancel a resting limit order and update status to CANCELLED")
    void cancelRestingLimitOrder() {
        String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201)
                .body("status", equalTo("NEW"))
                .extract().path("id");

        cancelOrder(orderId)
                .then()
                .statusCode(200)
                .body("status", equalTo("CANCELLED"));

        getOrder(orderId)
                .then()
                .statusCode(200)
                .body("status", equalTo("CANCELLED"));
    }

    @Test
    @DisplayName("Should reject cancellation of an already-filled order")
    void cannotCancelFilledOrder() {
        String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201)
                .body("status", equalTo("FILLED"))
                .extract().path("id");

        cancelOrder(orderId)
                .then()
                .statusCode(400)
                .body("error", equalTo("INVALID_ORDER"));
    }

    @Test
    @DisplayName("Should reject cancellation of an already-cancelled order")
    void cannotCancelAlreadyCancelledOrder() {
        String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201)
                .extract().path("id");

        cancelOrder(orderId).then().statusCode(200);

        cancelOrder(orderId)
                .then()
                .statusCode(400)
                .body("error", equalTo("INVALID_ORDER"));
    }

    @Test
    @DisplayName("Should return 404 when cancelling a non-existent order")
    void cancelNonExistentOrderReturns404() {
        cancelOrder("00000000-0000-0000-0000-000000000000")
                .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("Should release reserved balance when a buy order is cancelled")
    void cancelReleasesReservedBalance() {
        double balanceBefore = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");

        String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201)
                .body("status", equalTo("NEW"))
                .extract().path("id");

        double balanceAfterOrder = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");

        assertThat(balanceAfterOrder).isLessThan(balanceBefore);

        cancelOrder(orderId).then().statusCode(200);

        double balanceAfterCancel = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");

        assertThat(balanceAfterCancel).isCloseTo(balanceBefore, org.assertj.core.data.Offset.offset(0.01));
    }

    @Test
    @DisplayName("Should release reserved balance when a sell order is cancelled")
    void cancelSellOrderReleasesReservedBalance() {
        double balanceBefore = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        String orderId = placeOrder(TestDataFactory.limitSellOrder("BTCUSD", "1.0", "70000.00"))
                .then().statusCode(201)
                .body("status", equalTo("NEW"))
                .extract().path("id");

        double balanceAfterOrder = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        assertThat(balanceAfterOrder).isLessThan(balanceBefore);

        cancelOrder(orderId).then().statusCode(200);

        double balanceAfterCancel = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        assertThat(balanceAfterCancel).isCloseTo(balanceBefore, org.assertj.core.data.Offset.offset(0.01));
    }
}
