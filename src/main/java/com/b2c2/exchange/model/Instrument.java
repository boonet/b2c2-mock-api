package com.b2c2.exchange.model;

import java.math.BigDecimal;

public class Instrument {

    private String name;
    private String baseCurrency;
    private String quoteCurrency;
    private BigDecimal minQuantity;
    private BigDecimal maxQuantity;
    private BigDecimal quantityStep;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private BigDecimal priceStep;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }

    public String getQuoteCurrency() { return quoteCurrency; }
    public void setQuoteCurrency(String quoteCurrency) { this.quoteCurrency = quoteCurrency; }

    public BigDecimal getMinQuantity() { return minQuantity; }
    public void setMinQuantity(BigDecimal minQuantity) { this.minQuantity = minQuantity; }

    public BigDecimal getMaxQuantity() { return maxQuantity; }
    public void setMaxQuantity(BigDecimal maxQuantity) { this.maxQuantity = maxQuantity; }

    public BigDecimal getQuantityStep() { return quantityStep; }
    public void setQuantityStep(BigDecimal quantityStep) { this.quantityStep = quantityStep; }

    public BigDecimal getMinPrice() { return minPrice; }
    public void setMinPrice(BigDecimal minPrice) { this.minPrice = minPrice; }

    public BigDecimal getMaxPrice() { return maxPrice; }
    public void setMaxPrice(BigDecimal maxPrice) { this.maxPrice = maxPrice; }

    public BigDecimal getPriceStep() { return priceStep; }
    public void setPriceStep(BigDecimal priceStep) { this.priceStep = priceStep; }
}
