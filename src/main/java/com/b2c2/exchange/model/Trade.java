package com.b2c2.exchange.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class Trade {

    private UUID id;
    private UUID buyOrderId;
    private UUID sellOrderId;
    private String instrument;
    private BigDecimal price;
    private BigDecimal quantity;
    private Instant timestamp;

    public Trade() {
        this.id = UUID.randomUUID();
        this.timestamp = Instant.now();
    }

    public Trade(UUID buyOrderId, UUID sellOrderId, String instrument,
                 BigDecimal price, BigDecimal quantity) {
        this();
        this.buyOrderId = buyOrderId;
        this.sellOrderId = sellOrderId;
        this.instrument = instrument;
        this.price = price;
        this.quantity = quantity;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getBuyOrderId() { return buyOrderId; }
    public void setBuyOrderId(UUID buyOrderId) { this.buyOrderId = buyOrderId; }

    public UUID getSellOrderId() { return sellOrderId; }
    public void setSellOrderId(UUID sellOrderId) { this.sellOrderId = sellOrderId; }

    public String getInstrument() { return instrument; }
    public void setInstrument(String instrument) { this.instrument = instrument; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
