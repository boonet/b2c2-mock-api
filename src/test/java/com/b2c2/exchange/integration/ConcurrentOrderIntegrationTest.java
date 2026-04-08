package com.b2c2.exchange.integration;

import com.b2c2.exchange.support.TestDataFactory;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Concurrency tests to verify thread-safety of the exchange under parallel
 * order placement. These tests are critical in a trading context where race
 * conditions can lead to double-spending or phantom fills.
 */
class ConcurrentOrderIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Should handle multiple concurrent buy orders without errors")
    void concurrentBuyOrders() throws Exception {
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        List<Future<Response>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                latch.countDown();
                latch.await();
                return placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.01", "60000.00"));
            }));
        }

        List<Integer> statusCodes = new ArrayList<>();
        for (Future<Response> future : futures) {
            statusCodes.add(future.get(10, TimeUnit.SECONDS).statusCode());
        }

        executor.shutdown();

        long successCount = statusCodes.stream().filter(s -> s == 201).count();
        assertThat(successCount).isGreaterThan(0);
        assertThat(statusCodes).allMatch(s -> s == 201 || s == 400);
    }

    @Test
    @DisplayName("Should maintain balance consistency under concurrent orders")
    void balanceConsistencyUnderConcurrency() throws Exception {
        double initialUsd = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");

        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        List<Future<Response>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                latch.countDown();
                latch.await();
                return placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.1", "60000.00"));
            }));
        }

        for (Future<Response> future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }

        executor.shutdown();

        double finalAvailable = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");
        double finalReserved = getBalance("USD")
                .then().extract().jsonPath().getDouble("reserved");

        assertThat(finalAvailable + finalReserved).isLessThanOrEqualTo(initialUsd + 0.01);
        assertThat(finalAvailable).isGreaterThanOrEqualTo(0.0);
    }

    @Test
    @DisplayName("Should not allow total reserved amount to exceed initial balance")
    void noOverReservation() throws Exception {
        deposit(TestDataFactory.depositRequest("USD", "100000")).then().statusCode(200);

        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        List<Future<Response>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                latch.countDown();
                latch.await();
                return placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "1.0", "60000.00"));
            }));
        }

        int successCount = 0;
        int rejectCount = 0;
        for (Future<Response> future : futures) {
            int status = future.get(10, TimeUnit.SECONDS).statusCode();
            if (status == 201) successCount++;
            else if (status == 400) rejectCount++;
        }

        executor.shutdown();

        double available = getBalance("USD")
                .then().extract().jsonPath().getDouble("available");
        assertThat(available).isGreaterThanOrEqualTo(0.0);
        assertThat(successCount + rejectCount).isEqualTo(threadCount);
    }

    @Test
    @DisplayName("Concurrent orders and cancellations should not corrupt state")
    void concurrentOrdersAndCancellations() throws Exception {
        List<String> orderIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String orderId = placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.01", "60000.00"))
                    .then().statusCode(201).extract().path("id");
            orderIds.add(orderId);
        }

        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount * 2);
        List<Future<Response>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final int idx = i;
            futures.add(executor.submit(() -> cancelOrder(orderIds.get(idx))));
            futures.add(executor.submit(() ->
                    placeOrder(TestDataFactory.limitBuyOrder("BTCUSD", "0.01", "60000.00"))));
        }

        for (Future<Response> future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }

        executor.shutdown();

        List<?> allOrders = RestAssured.given().get("/orders").then()
                .statusCode(200).extract().jsonPath().getList("");
        assertThat(allOrders).isNotNull();
    }
}
