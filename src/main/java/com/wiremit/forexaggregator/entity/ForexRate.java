package com.wiremit.forexaggregator.entity;

import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "forex_rates")
@EntityListeners(AuditingEntityListener.class)
public class ForexRate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "base_currency", nullable = false)
    private String baseCurrency;

    @Column(name = "target_currency", nullable = false)
    private String targetCurrency;

    @Column(name = "currency_pair", nullable = false)
    private String currencyPair;

    @Column(name = "average_rate", precision = 19, scale = 8, nullable = false)
    private BigDecimal averageRate;

    @Column(name = "final_rate", precision = 19, scale = 8, nullable = false)
    private BigDecimal finalRate;

    @Column(name = "markup", precision = 5, scale = 4, nullable = false)
    private BigDecimal markup;

    @ElementCollection
    @CollectionTable(name = "rate_sources", joinColumns = @JoinColumn(name = "forex_rate_id"))
    @Column(name = "source_rate", precision = 19, scale = 8)
    private List<BigDecimal> sourceRates;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ForexRate() {}

    public ForexRate(String baseCurrency, String targetCurrency, BigDecimal averageRate, 
                     BigDecimal finalRate, BigDecimal markup, List<BigDecimal> sourceRates) {
        this.baseCurrency = baseCurrency;
        this.targetCurrency = targetCurrency;
        this.currencyPair = baseCurrency + "-" + targetCurrency;
        this.averageRate = averageRate;
        this.finalRate = finalRate;
        this.markup = markup;
        this.sourceRates = sourceRates;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { 
        this.baseCurrency = baseCurrency;
        updateCurrencyPair();
    }

    public String getTargetCurrency() { return targetCurrency; }
    public void setTargetCurrency(String targetCurrency) { 
        this.targetCurrency = targetCurrency;
        updateCurrencyPair();
    }

    public String getCurrencyPair() { return currencyPair; }

    public BigDecimal getAverageRate() { return averageRate; }
    public void setAverageRate(BigDecimal averageRate) { this.averageRate = averageRate; }

    public BigDecimal getFinalRate() { return finalRate; }
    public void setFinalRate(BigDecimal finalRate) { this.finalRate = finalRate; }

    public BigDecimal getMarkup() { return markup; }
    public void setMarkup(BigDecimal markup) { this.markup = markup; }

    public List<BigDecimal> getSourceRates() { return sourceRates; }
    public void setSourceRates(List<BigDecimal> sourceRates) { this.sourceRates = sourceRates; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    private void updateCurrencyPair() {
        if (baseCurrency != null && targetCurrency != null) {
            this.currencyPair = baseCurrency + "-" + targetCurrency;
        }
    }
}