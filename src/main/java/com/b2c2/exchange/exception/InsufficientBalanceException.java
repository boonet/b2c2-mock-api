package com.b2c2.exchange.exception;

public class InsufficientBalanceException extends RuntimeException {

    private final String currency;

    public InsufficientBalanceException(String currency, String message) {
        super(message);
        this.currency = currency;
    }

    public String getCurrency() { return currency; }
}
