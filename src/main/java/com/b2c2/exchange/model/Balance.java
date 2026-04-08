package com.b2c2.exchange.model;

import java.math.BigDecimal;

public class Balance {

    private String currency;
    private BigDecimal available;
    private BigDecimal reserved;

    public Balance() {}

    public Balance(String currency, BigDecimal available) {
        this.currency = currency;
        this.available = available;
        this.reserved = BigDecimal.ZERO;
    }

    public BigDecimal getTotal() {
        return available.add(reserved);
    }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getAvailable() { return available; }
    public void setAvailable(BigDecimal available) { this.available = available; }

    public BigDecimal getReserved() { return reserved; }
    public void setReserved(BigDecimal reserved) { this.reserved = reserved; }
}
