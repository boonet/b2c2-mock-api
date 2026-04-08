package com.b2c2.exchange.integration;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static io.restassured.RestAssured.given;

/**
 * Base class for all integration tests. Starts the full Spring Boot application
 * on a random port, configures REST Assured, and resets exchange state before
 * each test to guarantee isolation.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    @LocalServerPort
    protected int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "/api/v1";
        resetExchange();
    }

    protected void resetExchange() {
        given()
                .contentType(ContentType.JSON)
                .post("/admin/reset")
                .then()
                .statusCode(200);
    }

    protected String wsUrl(String path) {
        return "ws://localhost:" + port + path;
    }

    protected Response placeOrder(Map<String, Object> order) {
        return given()
                .contentType(ContentType.JSON)
                .body(order)
                .post("/orders");
    }

    protected Response getOrder(String orderId) {
        return given()
                .get("/orders/" + orderId);
    }

    protected Response cancelOrder(String orderId) {
        return given()
                .delete("/orders/" + orderId);
    }

    protected Response getBalances() {
        return given().get("/balances");
    }

    protected Response getBalance(String currency) {
        return given().get("/balances/" + currency);
    }

    protected Response deposit(Map<String, Object> request) {
        return given()
                .contentType(ContentType.JSON)
                .body(request)
                .post("/balances/deposit");
    }

    protected Response getOrderBook(String instrument) {
        return given().get("/orderbook/" + instrument);
    }

    protected Response getInstruments() {
        return given().get("/instruments");
    }
}
