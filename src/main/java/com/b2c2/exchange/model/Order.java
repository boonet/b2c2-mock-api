package com.b2c2.exchange.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class Order {

    private UUID id;
    private String clientOrderId;
    private String instrument;
    private OrderSide side;
    private OrderType type;
    private BigDecimal quantity;
    private BigDecimal price;
    private BigDecimal filledQuantity;
    private BigDecimal averageFilledPrice;
    private OrderStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    public Order() {
        this.id = UUID.randomUUID();
        this.filledQuantity = BigDecimal.ZERO;
        this.averageFilledPrice = BigDecimal.ZERO;
        this.status = OrderStatus.NEW;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public BigDecimal getRemainingQuantity() {
        return quantity.subtract(filledQuantity);
    }

    public boolean isTerminal() {
        return status == OrderStatus.FILLED
                || status == OrderStatus.CANCELLED
                || status == OrderStatus.REJECTED;
    }

    public void addFill(BigDecimal fillQuantity, BigDecimal fillPrice) {
        BigDecimal totalCost = averageFilledPrice.multiply(filledQuantity)
                .add(fillPrice.multiply(fillQuantity));
        filledQuantity = filledQuantity.add(fillQuantity);
        averageFilledPrice = filledQuantity.compareTo(BigDecimal.ZERO) > 0
                ? totalCost.divide(filledQuantity, 10, java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        if (filledQuantity.compareTo(quantity) >= 0) {
            status = OrderStatus.FILLED;
        } else {
            status = OrderStatus.PARTIALLY_FILLED;
        }
        updatedAt = Instant.now();
    }

    // Getters and setters

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getClientOrderId() { return clientOrderId; }
    public void setClientOrderId(String clientOrderId) { this.clientOrderId = clientOrderId; }

    public String getInstrument() { return instrument; }
    public void setInstrument(String instrument) { this.instrument = instrument; }

    public OrderSide getSide() { return side; }
    public void setSide(OrderSide side) { this.side = side; }

    public OrderType getType() { return type; }
    public void setType(OrderType type) { this.type = type; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getFilledQuantity() { return filledQuantity; }
    public void setFilledQuantity(BigDecimal filledQuantity) { this.filledQuantity = filledQuantity; }

    public BigDecimal getAverageFilledPrice() { return averageFilledPrice; }
    public void setAverageFilledPrice(BigDecimal averageFilledPrice) { this.averageFilledPrice = averageFilledPrice; }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; this.updatedAt = Instant.now(); }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
