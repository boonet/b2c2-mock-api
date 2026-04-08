package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests for balance management: initial state, deposits, reservation during
 * order placement, settlement after trades, and insufficient balance rejection.
 */
class BalanceManagementIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Should return initial balances for all configured currencies")
    void initialBalancesPresent() {
        getBalances()
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(3))
                .body("currency", hasItems("BTC", "ETH", "USD"));
    }

    @Test
    @DisplayName("Should return individual balance by currency")
    void getIndividualBalance() {
        double available = getBalance("USD")
                .then().statusCode(200)
                .body("currency", equalTo("USD"))
                .extract().jsonPath().getDouble("available");

        assertThat(available).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("Should increase available balance after deposit")
    void depositIncreasesBalance() {
        double before = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        deposit(TestDataFactory.depositRequest("BTC", "5.0")).then().statusCode(200);

        double after = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        assertThat(after).isCloseTo(before + 5.0, org.assertj.core.data.Offset.offset(0.01));
    }

    @Test
    @DisplayName("Should reserve quote currency when placing a buy order")
    void buyOrderReservesQuoteCurrency() {
        double usdBefore = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201).body("status", equalTo("NEW"));

        double usdAfter = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");
        double usdReserved = getBalance("USD")
                .then().extract().jsonPath().getDouble("reserved");

        assertThat(usdAfter).isLessThan(usdBefore);
        assertThat(usdReserved).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("Should reserve base currency when placing a sell order")
    void sellOrderReservesBaseCurrency() {
        double btcBefore = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        placeOrder(TestDataFactory.limitSellOrder("BTCUSD", "1.0", "70000.00"))
                .then().statusCode(201).body("status", equalTo("NEW"));

        double btcAfter = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        assertThat(btcAfter).isLessThan(btcBefore);
    }

    @Test
    @DisplayName("Should credit base currency after a buy order fills")
    void buyOrderFillCreditsBaseCurrency() {
        double btcBefore = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "66000.00"))
                .then().statusCode(201).body("status", equalTo("FILLED"));

        double btcAfter = getBalance("BTC")
                .then().extract().jsonPath().getDouble("available");

        assertThat(btcAfter).isGreaterThan(btcBefore);
    }

    @Test
    @DisplayName("Should credit quote currency after a sell order fills")
    void sellOrderFillCreditsQuoteCurrency() {
        double usdBefore = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");

        placeOrder(TestDataFactory.limitSellOrder("BTCUSD", "1.0", "64000.00"))
                .then().statusCode(201).body("status", equalTo("FILLED"));

        double usdAfter = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");

        assertThat(usdAfter).isGreaterThan(usdBefore);
    }

    @Test
    @DisplayName("Should reject order when insufficient balance")
    void insufficientBalanceRejected() {
        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "100.0", "65000.00"))
                .then()
                .statusCode(400)
                .body("error", equalTo("INSUFFICIENT_BALANCE"));
    }

    @Test
    @DisplayName("Should reject sell order when insufficient base currency")
    void insufficientBaseCurrencyForSell() {
        placeOrder(TestDataFactory.limitSellOrder("BTCUSD", "50.0", "65000.00"))
                .then()
                .statusCode(400)
                .body("error", equalTo("INSUFFICIENT_BALANCE"));
    }

    @Test
    @DisplayName("Total balance should equal available plus reserved")
    void totalBalanceConsistency() {
        placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"))
                .then().statusCode(201);

        double available = getBalance("USD").then().extract().jsonPath().getDouble("available");
        double reserved = getBalance("USD").then().extract().jsonPath().getDouble("reserved");
        double total = getBalance("USD").then().extract().jsonPath().getDouble("total");

        assertThat(total).isCloseTo(available + reserved, org.assertj.core.data.Offset.offset(0.01));
    }
}
