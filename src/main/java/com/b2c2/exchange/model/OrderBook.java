package com.b2c2.exchange.model;

import java.time.Instant;
import java.util.List;

public class OrderBook {

    private String instrument;
    private List<OrderBookEntry> bids;
    private List<OrderBookEntry> asks;
    private Instant timestamp;

    public OrderBook() {}

    public OrderBook(String instrument, List<OrderBookEntry> bids, List<OrderBookEntry> asks) {
        this.instrument = instrument;
        this.bids = bids;
        this.asks = asks;
        this.timestamp = Instant.now();
    }

    public String getInstrument() { return instrument; }
    public void setInstrument(String instrument) { this.instrument = instrument; }

    public List<OrderBookEntry> getBids() { return bids; }
    public void setBids(List<OrderBookEntry> bids) { this.bids = bids; }

    public List<OrderBookEntry> getAsks() { return asks; }
    public void setAsks(List<OrderBookEntry> asks) { this.asks = asks; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
