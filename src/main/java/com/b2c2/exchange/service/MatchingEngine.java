package com.b2c2.exchange.service;

import com.b2c2.exchange.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Simulates price-time priority matching against the seeded order book.
 * Buy orders match against ask liquidity; sell orders match against bid liquidity.
 * Market orders match at the best available price. Limit orders only match at
 * their price or better. Unmatched limit order remainder rests on the book.
 */
@Service
public class MatchingEngine {

    private static final Logger log = LoggerFactory.getLogger(MatchingEngine.class);

    private final OrderBookService orderBookService;

    public MatchingEngine(OrderBookService orderBookService) {
        this.orderBookService = orderBookService;
    }

    public List<Trade> match(Order order) {
        List<Trade> trades = new ArrayList<>();

        if (order.getSide() == OrderSide.BUY) {
            matchBuyOrder(order, trades);
        } else {
            matchSellOrder(order, trades);
        }

        if (!order.isTerminal() && order.getType() == OrderType.LIMIT) {
            BigDecimal remaining = order.getRemainingQuantity();
            if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                if (order.getSide() == OrderSide.BUY) {
                    orderBookService.addBid(order.getInstrument(), order.getPrice(), remaining);
                } else {
                    orderBookService.addAsk(order.getInstrument(), order.getPrice(), remaining);
                }
                log.debug("Resting order {} on book: {} {} @ {}",
                        order.getId(), remaining, order.getInstrument(), order.getPrice());
            }
        }

        return trades;
    }

    private void matchBuyOrder(Order order, List<Trade> trades) {
        BigDecimal remaining = order.getRemainingQuantity();
        BigDecimal limitPrice = order.getType() == OrderType.MARKET ? null : order.getPrice();

        BigDecimal filled = orderBookService.consumeAskLiquidity(
                order.getInstrument(), limitPrice, remaining);

        if (filled.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal matchPrice = determineMatchPrice(order);
            Trade trade = new Trade(order.getId(), syntheticCounterpartyId(),
                    order.getInstrument(), matchPrice, filled);
            trades.add(trade);
            order.addFill(filled, matchPrice);
            log.info("BUY matched: {} {} @ {} for order {}",
                    filled, order.getInstrument(), matchPrice, order.getId());
        }
    }

    private void matchSellOrder(Order order, List<Trade> trades) {
        BigDecimal remaining = order.getRemainingQuantity();
        BigDecimal limitPrice = order.getType() == OrderType.MARKET ? null : order.getPrice();

        BigDecimal filled = orderBookService.consumeBidLiquidity(
                order.getInstrument(), limitPrice, remaining);

        if (filled.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal matchPrice = determineMatchPrice(order);
            Trade trade = new Trade(syntheticCounterpartyId(), order.getId(),
                    order.getInstrument(), matchPrice, filled);
            trades.add(trade);
            order.addFill(filled, matchPrice);
            log.info("SELL matched: {} {} @ {} for order {}",
                    filled, order.getInstrument(), matchPrice, order.getId());
        }
    }

    private BigDecimal determineMatchPrice(Order order) {
        if (order.getType() == OrderType.MARKET) {
            BigDecimal bestPrice = order.getSide() == OrderSide.BUY
                    ? orderBookService.getBestAsk(order.getInstrument())
                    : orderBookService.getBestBid(order.getInstrument());
            return bestPrice != null ? bestPrice : order.getPrice();
        }
        return order.getPrice();
    }

    private UUID syntheticCounterpartyId() {
        return UUID.randomUUID();
    }
}
