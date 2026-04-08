package com.b2c2.exchange.service;

import com.b2c2.exchange.exception.InvalidOrderException;
import com.b2c2.exchange.exception.OrderNotFoundException;
import com.b2c2.exchange.model.*;
import com.b2c2.exchange.model.request.PlaceOrderRequest;
import com.b2c2.exchange.websocket.MarketDataWebSocketHandler;
import com.b2c2.exchange.websocket.OrderUpdateWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final InstrumentService instrumentService;
    private final BalanceService balanceService;
    private final MatchingEngine matchingEngine;
    private final OrderBookService orderBookService;
    private final MarketDataWebSocketHandler marketDataHandler;
    private final OrderUpdateWebSocketHandler orderUpdateHandler;

    private final ConcurrentHashMap<UUID, Order> orders = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, List<Trade>> trades = new ConcurrentHashMap<>();

    public OrderService(InstrumentService instrumentService,
                        BalanceService balanceService,
                        MatchingEngine matchingEngine,
                        OrderBookService orderBookService,
                        MarketDataWebSocketHandler marketDataHandler,
                        OrderUpdateWebSocketHandler orderUpdateHandler) {
        this.instrumentService = instrumentService;
        this.balanceService = balanceService;
        this.matchingEngine = matchingEngine;
        this.orderBookService = orderBookService;
        this.marketDataHandler = marketDataHandler;
        this.orderUpdateHandler = orderUpdateHandler;
    }

    public Order placeOrder(PlaceOrderRequest request) {
        validateOrder(request);

        Order order = buildOrder(request);
        Instrument instrument = instrumentService.getInstrument(request.getInstrument()).orElseThrow();

        reserveBalance(order, instrument);

        orders.put(order.getId(), order);
        log.info("Order placed: {} {} {} {} @ {}",
                order.getId(), order.getSide(), order.getQuantity(),
                order.getInstrument(), order.getPrice());

        orderUpdateHandler.broadcastOrderUpdate(order);

        List<Trade> orderTrades = matchingEngine.match(order);
        if (!orderTrades.isEmpty()) {
            trades.computeIfAbsent(order.getId(), k -> new ArrayList<>()).addAll(orderTrades);
            settleTradesBalance(order, instrument, orderTrades);
            orderUpdateHandler.broadcastOrderUpdate(order);
            marketDataHandler.broadcastOrderBookUpdate(order.getInstrument(),
                    orderBookService.getOrderBook(order.getInstrument()));
        }

        return order;
    }

    public Order getOrder(UUID orderId) {
        Order order = orders.get(orderId);
        if (order == null) {
            throw new OrderNotFoundException(orderId);
        }
        return order;
    }

    public List<Order> getAllOrders() {
        return new ArrayList<>(orders.values());
    }

    public List<Order> getOrdersByInstrument(String instrument) {
        return orders.values().stream()
                .filter(o -> o.getInstrument().equals(instrument))
                .collect(Collectors.toList());
    }

    public Order cancelOrder(UUID orderId) {
        Order order = getOrder(orderId);

        if (order.isTerminal()) {
            throw new InvalidOrderException(
                    String.format("Cannot cancel order %s — current status: %s", orderId, order.getStatus()));
        }

        Instrument instrument = instrumentService.getInstrument(order.getInstrument()).orElseThrow();

        BigDecimal remaining = order.getRemainingQuantity();
        if (remaining.compareTo(BigDecimal.ZERO) > 0 && order.getType() == OrderType.LIMIT) {
            if (order.getSide() == OrderSide.BUY) {
                orderBookService.removeBid(order.getInstrument(), order.getPrice(), remaining);
            } else {
                orderBookService.removeAsk(order.getInstrument(), order.getPrice(), remaining);
            }
        }

        releaseRemainingReservation(order, instrument);
        order.setStatus(OrderStatus.CANCELLED);

        log.info("Order cancelled: {}", orderId);
        orderUpdateHandler.broadcastOrderUpdate(order);
        marketDataHandler.broadcastOrderBookUpdate(order.getInstrument(),
                orderBookService.getOrderBook(order.getInstrument()));

        return order;
    }

    public List<Trade> getTradesForOrder(UUID orderId) {
        return trades.getOrDefault(orderId, Collections.emptyList());
    }

    public List<Trade> getAllTrades() {
        return trades.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }

    public void resetState() {
        orders.clear();
        trades.clear();
    }

    private void validateOrder(PlaceOrderRequest request) {
        if (!instrumentService.isValidInstrument(request.getInstrument())) {
            throw new InvalidOrderException("Unknown instrument: " + request.getInstrument());
        }

        Instrument instrument = instrumentService.getInstrument(request.getInstrument()).orElseThrow();

        if (request.getType() == OrderType.LIMIT && request.getPrice() == null) {
            throw new InvalidOrderException("Price is required for LIMIT orders");
        }

        if (request.getQuantity().compareTo(instrument.getMinQuantity()) < 0) {
            throw new InvalidOrderException(String.format(
                    "Quantity %s is below minimum %s for %s",
                    request.getQuantity(), instrument.getMinQuantity(), instrument.getName()));
        }

        if (request.getQuantity().compareTo(instrument.getMaxQuantity()) > 0) {
            throw new InvalidOrderException(String.format(
                    "Quantity %s exceeds maximum %s for %s",
                    request.getQuantity(), instrument.getMaxQuantity(), instrument.getName()));
        }

        if (request.getPrice() != null) {
            if (request.getPrice().compareTo(instrument.getMinPrice()) < 0) {
                throw new InvalidOrderException(String.format(
                        "Price %s is below minimum %s for %s",
                        request.getPrice(), instrument.getMinPrice(), instrument.getName()));
            }
            if (request.getPrice().compareTo(instrument.getMaxPrice()) > 0) {
                throw new InvalidOrderException(String.format(
                        "Price %s exceeds maximum %s for %s",
                        request.getPrice(), instrument.getMaxPrice(), instrument.getName()));
            }
        }
    }

    private Order buildOrder(PlaceOrderRequest request) {
        Order order = new Order();
        order.setClientOrderId(request.getClientOrderId());
        order.setInstrument(request.getInstrument());
        order.setSide(request.getSide());
        order.setType(request.getType());
        order.setQuantity(request.getQuantity());
        order.setPrice(request.getPrice());
        return order;
    }

    private void reserveBalance(Order order, Instrument instrument) {
        if (order.getSide() == OrderSide.BUY) {
            BigDecimal cost;
            if (order.getType() == OrderType.MARKET) {
                BigDecimal bestAsk = orderBookService.getBestAsk(order.getInstrument());
                BigDecimal estimatedPrice = bestAsk != null ? bestAsk : new BigDecimal("999999");
                cost = order.getQuantity().multiply(estimatedPrice);
            } else {
                cost = order.getQuantity().multiply(order.getPrice());
            }
            balanceService.reserve(instrument.getQuoteCurrency(), cost);
        } else {
            balanceService.reserve(instrument.getBaseCurrency(), order.getQuantity());
        }
    }

    private void settleTradesBalance(Order order, Instrument instrument, List<Trade> orderTrades) {
        for (Trade trade : orderTrades) {
            BigDecimal tradeCost = trade.getPrice().multiply(trade.getQuantity());
            if (order.getSide() == OrderSide.BUY) {
                balanceService.settleReservation(instrument.getQuoteCurrency(), tradeCost);
                balanceService.credit(instrument.getBaseCurrency(), trade.getQuantity());
            } else {
                balanceService.settleReservation(instrument.getBaseCurrency(), trade.getQuantity());
                balanceService.credit(instrument.getQuoteCurrency(), tradeCost);
            }
        }
    }

    private void releaseRemainingReservation(Order order, Instrument instrument) {
        BigDecimal remaining = order.getRemainingQuantity();
        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            if (order.getSide() == OrderSide.BUY) {
                BigDecimal cost = remaining.multiply(
                        order.getPrice() != null ? order.getPrice() : BigDecimal.ZERO);
                balanceService.releaseReservation(instrument.getQuoteCurrency(), cost);
            } else {
                balanceService.releaseReservation(instrument.getBaseCurrency(), remaining);
            }
        }
    }
}
