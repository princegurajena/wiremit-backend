package com.wiremit.forexaggregator.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ForexRateResponse {
    private String currencyPair;
    private String baseCurrency;
    private String targetCurrency;
    private BigDecimal rate;
    private BigDecimal markup;
    private LocalDateTime timestamp;

    public ForexRateResponse() {}

    public ForexRateResponse(String currencyPair, String baseCurrency, String targetCurrency, 
                           BigDecimal rate, BigDecimal markup, LocalDateTime timestamp) {
        this.currencyPair = currencyPair;
        this.baseCurrency = baseCurrency;
        this.targetCurrency = targetCurrency;
        this.rate = rate;
        this.markup = markup;
        this.timestamp = timestamp;
    }

    public String getCurrencyPair() { return currencyPair; }
    public void setCurrencyPair(String currencyPair) { this.currencyPair = currencyPair; }

    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }

    public String getTargetCurrency() { return targetCurrency; }
    public void setTargetCurrency(String targetCurrency) { this.targetCurrency = targetCurrency; }

    public BigDecimal getRate() { return rate; }
    public void setRate(BigDecimal rate) { this.rate = rate; }

    public BigDecimal getMarkup() { return markup; }
    public void setMarkup(BigDecimal markup) { this.markup = markup; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}