package com.b2c2.exchange.config;

import com.b2c2.exchange.model.Instrument;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "exchange")
public class ExchangeProperties {

    private List<Instrument> instruments;
    private Map<String, BigDecimal> initialBalances;
    private int orderBookDepth = 10;

    public List<Instrument> getInstruments() { return instruments; }
    public void setInstruments(List<Instrument> instruments) { this.instruments = instruments; }

    public Map<String, BigDecimal> getInitialBalances() { return initialBalances; }
    public void setInitialBalances(Map<String, BigDecimal> initialBalances) { this.initialBalances = initialBalances; }

    public int getOrderBookDepth() { return orderBookDepth; }
    public void setOrderBookDepth(int orderBookDepth) { this.orderBookDepth = orderBookDepth; }
}
