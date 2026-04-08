package com.b2c2.exchange.service;

import com.b2c2.exchange.config.ExchangeProperties;
import com.b2c2.exchange.exception.InsufficientBalanceException;
import com.b2c2.exchange.model.Balance;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BalanceService {

    private static final Logger log = LoggerFactory.getLogger(BalanceService.class);

    private final ExchangeProperties properties;
    private final ConcurrentHashMap<String, Balance> balances = new ConcurrentHashMap<>();

    public BalanceService(ExchangeProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() {
        resetBalances();
    }

    public void resetBalances() {
        balances.clear();
        if (properties.getInitialBalances() != null) {
            properties.getInitialBalances().forEach((currency, amount) ->
                    balances.put(currency, new Balance(currency, amount)));
        }
        log.info("Balances initialized: {}", balances.keySet());
    }

    public List<Balance> getAllBalances() {
        return new ArrayList<>(balances.values());
    }

    public Balance getBalance(String currency) {
        return balances.computeIfAbsent(currency, c -> new Balance(c, BigDecimal.ZERO));
    }

    public synchronized void deposit(String currency, BigDecimal amount) {
        Balance balance = getBalance(currency);
        balance.setAvailable(balance.getAvailable().add(amount));
        log.debug("Deposited {} {} — available: {}", amount, currency, balance.getAvailable());
    }

    public synchronized void reserve(String currency, BigDecimal amount) {
        Balance balance = getBalance(currency);
        if (balance.getAvailable().compareTo(amount) < 0) {
            throw new InsufficientBalanceException(currency,
                    String.format("Insufficient %s balance: available=%s, required=%s",
                            currency, balance.getAvailable(), amount));
        }
        balance.setAvailable(balance.getAvailable().subtract(amount));
        balance.setReserved(balance.getReserved().add(amount));
        log.debug("Reserved {} {} — available: {}, reserved: {}",
                amount, currency, balance.getAvailable(), balance.getReserved());
    }

    public synchronized void releaseReservation(String currency, BigDecimal amount) {
        Balance balance = getBalance(currency);
        BigDecimal releaseAmount = amount.min(balance.getReserved());
        balance.setReserved(balance.getReserved().subtract(releaseAmount));
        balance.setAvailable(balance.getAvailable().add(releaseAmount));
        log.debug("Released reservation {} {} — available: {}, reserved: {}",
                releaseAmount, currency, balance.getAvailable(), balance.getReserved());
    }

    public synchronized void settleReservation(String currency, BigDecimal amount) {
        Balance balance = getBalance(currency);
        balance.setReserved(balance.getReserved().subtract(amount));
        log.debug("Settled {} {} from reserved — reserved: {}",
                amount, currency, balance.getReserved());
    }

    public synchronized void credit(String currency, BigDecimal amount) {
        Balance balance = getBalance(currency);
        balance.setAvailable(balance.getAvailable().add(amount));
        log.debug("Credited {} {} — available: {}", amount, currency, balance.getAvailable());
    }

    public Map<String, Balance> getBalancesMap() {
        return balances;
    }
}
