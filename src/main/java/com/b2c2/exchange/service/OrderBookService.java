package com.b2c2.exchange.service;

import com.b2c2.exchange.config.ExchangeProperties;
import com.b2c2.exchange.model.Instrument;
import com.b2c2.exchange.model.OrderBook;
import com.b2c2.exchange.model.OrderBookEntry;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Maintains order book state per instrument. The book is seeded with simulated
 * market-maker liquidity so that integration tests can exercise matching logic
 * against a realistic order book.
 */
@Service
public class OrderBookService {

    private static final Logger log = LoggerFactory.getLogger(OrderBookService.class);

    private static final Map<String, BigDecimal> REFERENCE_PRICES = Map.of(
            "BTCUSD", new BigDecimal("65000.00"),
            "ETHUSD", new BigDecimal("3200.00"),
            "ETHBTC", new BigDecimal("0.049230")
    );

    private final ExchangeProperties properties;

    // instrument -> sorted bids (desc by price)
    private final ConcurrentHashMap<String, TreeMap<BigDecimal, BigDecimal>> bids = new ConcurrentHashMap<>();
    // instrument -> sorted asks (asc by price)
    private final ConcurrentHashMap<String, TreeMap<BigDecimal, BigDecimal>> asks = new ConcurrentHashMap<>();

    public OrderBookService(ExchangeProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() {
        seedOrderBooks();
    }

    public void seedOrderBooks() {
        bids.clear();
        asks.clear();

        for (Instrument instrument : properties.getInstruments()) {
            TreeMap<BigDecimal, BigDecimal> instrumentBids = new TreeMap<>(Comparator.reverseOrder());
            TreeMap<BigDecimal, BigDecimal> instrumentAsks = new TreeMap<>();

            BigDecimal refPrice = REFERENCE_PRICES.getOrDefault(
                    instrument.getName(), new BigDecimal("100.00"));
            BigDecimal spread = refPrice.multiply(new BigDecimal("0.001"));
            BigDecimal step = instrument.getPriceStep().max(spread.divide(BigDecimal.TEN, 10, RoundingMode.HALF_UP));

            BigDecimal bidStart = refPrice.subtract(spread.divide(new BigDecimal("2"), 10, RoundingMode.HALF_UP));
            BigDecimal askStart = refPrice.add(spread.divide(new BigDecimal("2"), 10, RoundingMode.HALF_UP));

            for (int i = 0; i < properties.getOrderBookDepth(); i++) {
                BigDecimal bidPrice = bidStart.subtract(step.multiply(BigDecimal.valueOf(i)))
                        .setScale(instrument.getPriceStep().scale(), RoundingMode.HALF_UP);
                BigDecimal askPrice = askStart.add(step.multiply(BigDecimal.valueOf(i)))
                        .setScale(instrument.getPriceStep().scale(), RoundingMode.HALF_UP);
                BigDecimal qty = new BigDecimal("1.5").add(BigDecimal.valueOf(i).multiply(new BigDecimal("0.5")));

                instrumentBids.put(bidPrice, qty);
                instrumentAsks.put(askPrice, qty);
            }

            bids.put(instrument.getName(), instrumentBids);
            asks.put(instrument.getName(), instrumentAsks);
            log.info("Seeded order book for {} — best bid: {}, best ask: {}",
                    instrument.getName(),
                    instrumentBids.firstKey(),
                    instrumentAsks.firstKey());
        }
    }

    public OrderBook getOrderBook(String instrument) {
        TreeMap<BigDecimal, BigDecimal> instrumentBids = bids.getOrDefault(instrument, new TreeMap<>(Comparator.reverseOrder()));
        TreeMap<BigDecimal, BigDecimal> instrumentAsks = asks.getOrDefault(instrument, new TreeMap<>());

        List<OrderBookEntry> bidEntries = instrumentBids.entrySet().stream()
                .limit(properties.getOrderBookDepth())
                .map(e -> new OrderBookEntry(e.getKey(), e.getValue()))
                .toList();

        List<OrderBookEntry> askEntries = instrumentAsks.entrySet().stream()
                .limit(properties.getOrderBookDepth())
                .map(e -> new OrderBookEntry(e.getKey(), e.getValue()))
                .toList();

        return new OrderBook(instrument, bidEntries, askEntries);
    }

    public BigDecimal getBestBid(String instrument) {
        TreeMap<BigDecimal, BigDecimal> instrumentBids = bids.get(instrument);
        return (instrumentBids != null && !instrumentBids.isEmpty()) ? instrumentBids.firstKey() : null;
    }

    public BigDecimal getBestAsk(String instrument) {
        TreeMap<BigDecimal, BigDecimal> instrumentAsks = asks.get(instrument);
        return (instrumentAsks != null && !instrumentAsks.isEmpty()) ? instrumentAsks.firstKey() : null;
    }

    /**
     * Consume liquidity from the ask side (for a buy order matching).
     * Returns the quantity actually consumed at the given price level.
     */
    public BigDecimal consumeAskLiquidity(String instrument, BigDecimal price, BigDecimal quantity) {
        return consumeLiquidity(asks.get(instrument), price, quantity, true);
    }

    /**
     * Consume liquidity from the bid side (for a sell order matching).
     */
    public BigDecimal consumeBidLiquidity(String instrument, BigDecimal price, BigDecimal quantity) {
        return consumeLiquidity(bids.get(instrument), price, quantity, false);
    }

    private BigDecimal consumeLiquidity(TreeMap<BigDecimal, BigDecimal> book,
                                        BigDecimal limitPrice, BigDecimal quantity, boolean isAsk) {
        if (book == null || book.isEmpty()) return BigDecimal.ZERO;

        BigDecimal remaining = quantity;
        BigDecimal consumed = BigDecimal.ZERO;
        Iterator<Map.Entry<BigDecimal, BigDecimal>> it = book.entrySet().iterator();

        while (it.hasNext() && remaining.compareTo(BigDecimal.ZERO) > 0) {
            Map.Entry<BigDecimal, BigDecimal> level = it.next();
            BigDecimal levelPrice = level.getKey();

            boolean priceAcceptable = isAsk
                    ? (limitPrice == null || limitPrice.compareTo(levelPrice) >= 0)
                    : (limitPrice == null || limitPrice.compareTo(levelPrice) <= 0);

            if (!priceAcceptable) break;

            BigDecimal available = level.getValue();
            BigDecimal fill = remaining.min(available);
            consumed = consumed.add(fill);
            remaining = remaining.subtract(fill);

            if (fill.compareTo(available) >= 0) {
                it.remove();
            } else {
                level.setValue(available.subtract(fill));
            }
        }

        return consumed;
    }

    public void addBid(String instrument, BigDecimal price, BigDecimal quantity) {
        bids.computeIfAbsent(instrument, k -> new TreeMap<>(Comparator.reverseOrder()))
                .merge(price, quantity, BigDecimal::add);
    }

    public void addAsk(String instrument, BigDecimal price, BigDecimal quantity) {
        asks.computeIfAbsent(instrument, k -> new TreeMap<>())
                .merge(price, quantity, BigDecimal::add);
    }

    public void removeBid(String instrument, BigDecimal price, BigDecimal quantity) {
        TreeMap<BigDecimal, BigDecimal> instrumentBids = bids.get(instrument);
        if (instrumentBids != null) {
            instrumentBids.computeIfPresent(price, (k, v) -> {
                BigDecimal newQty = v.subtract(quantity);
                return newQty.compareTo(BigDecimal.ZERO) <= 0 ? null : newQty;
            });
        }
    }

    public void removeAsk(String instrument, BigDecimal price, BigDecimal quantity) {
        TreeMap<BigDecimal, BigDecimal> instrumentAsks = asks.get(instrument);
        if (instrumentAsks != null) {
            instrumentAsks.computeIfPresent(price, (k, v) -> {
                BigDecimal newQty = v.subtract(quantity);
                return newQty.compareTo(BigDecimal.ZERO) <= 0 ? null : newQty;
            });
        }
    }
}
