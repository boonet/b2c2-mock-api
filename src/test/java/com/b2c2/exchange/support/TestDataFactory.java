package com.b2c2.exchange.support;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Centralised factory for constructing request payloads used across integration tests.
 * Uses Maps to construct JSON bodies, keeping tests decoupled from request DTOs.
 */
public final class TestDataFactory {

    private TestDataFactory() {}

    public static Map<String, Object> limitBuyOrder(String instrument, String quantity, String price) {
        return orderRequest(instrument, "BUY", "LIMIT", quantity, price, null);
    }

    public static Map<String, Object> limitSellOrder(String instrument, String quantity, String price) {
        return orderRequest(instrument, "SELL", "LIMIT", quantity, price, null);
    }

    public static Map<String, Object> marketBuyOrder(String instrument, String quantity) {
        return orderRequest(instrument, "BUY", "MARKET", quantity, null, null);
    }

    public static Map<String, Object> marketSellOrder(String instrument, String quantity) {
        return orderRequest(instrument, "SELL", "MARKET", quantity, null, null);
    }

    public static Map<String, Object> limitBuyOrderWithClientId(
            String instrument, String quantity, String price, String clientOrderId) {
        return orderRequest(instrument, "BUY", "LIMIT", quantity, price, clientOrderId);
    }

    public static Map<String, Object> depositRequest(String currency, String amount) {
        Map<String, Object> request = new HashMap<>();
        request.put("currency", currency);
        request.put("amount", new BigDecimal(amount));
        return request;
    }

    private static Map<String, Object> orderRequest(String instrument, String side, String type,
                                                     String quantity, String price, String clientOrderId) {
        Map<String, Object> request = new HashMap<>();
        request.put("instrument", instrument);
        request.put("side", side);
        request.put("type", type);
        request.put("quantity", new BigDecimal(quantity));
        if (price != null) {
            request.put("price", new BigDecimal(price));
        }
        if (clientOrderId != null) {
            request.put("clientOrderId", clientOrderId);
        }
        return request;
    }
}
