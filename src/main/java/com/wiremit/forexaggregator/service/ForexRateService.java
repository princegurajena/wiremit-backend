package com.wiremit.forexaggregator.service;

import com.wiremit.forexaggregator.dto.ForexRateResponse;
import com.wiremit.forexaggregator.entity.ForexRate;
import com.wiremit.forexaggregator.exception.UnsupportedCurrencyPairException;
import com.wiremit.forexaggregator.repository.ForexRateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
public class ForexRateService {
    
    private static final Logger logger = LoggerFactory.getLogger(ForexRateService.class);
    
    @Autowired
    private ForexApiClient forexApiClient;
    
    @Autowired
    private ForexRateRepository forexRateRepository;
    
    @Value("${forex.markup:0.10}")
    private BigDecimal markup;

    @Value("${forex.supported-pairs}")
    private List<String> currencyPairs;

    @Scheduled(fixedRateString = "${forex.refresh.interval:3600000}")
    public void refreshAllRates() {
        logger.info("Starting scheduled forex rate refresh...");

        try {
            List<CompletableFuture<Void>> futures = new ArrayList<>();

            for (String pair : currencyPairs) {
                String[] currencies = pair.split("-");
                futures.add(aggregateAndSaveRate(currencies[0], currencies[1]));
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            logger.info("Completed scheduled forex rate refresh for {} pairs", currencyPairs.size());
        } catch (Exception e) {
            logger.error("Error during scheduled rate refresh: {}", e.getMessage(), e);
        }
    }

    @Async
    public CompletableFuture<Void> aggregateAndSaveRate(String baseCurrency, String targetCurrency) {
        try {
            logger.debug("Aggregating rate for {}-{}", baseCurrency, targetCurrency);
            
            List<CompletableFuture<Map<String, BigDecimal>>> apiFutures = Arrays.asList(
                CompletableFuture.supplyAsync(() -> forexApiClient.fetchRatesFromExchangeRateApi(baseCurrency)),
                CompletableFuture.supplyAsync(() -> forexApiClient.fetchRatesFromFixer(baseCurrency)),
                CompletableFuture.supplyAsync(() -> forexApiClient.fetchRatesFromCurrencyLayer(baseCurrency))
            );

            CompletableFuture<List<Map<String, BigDecimal>>> allRates = CompletableFuture.allOf(
                apiFutures.toArray(new CompletableFuture[0])
            ).thenApply(v -> apiFutures.stream()
                .map(CompletableFuture::join)
                .collect(Collectors.toList())
            );

            List<Map<String, BigDecimal>> ratesList = allRates.join();
            
            List<BigDecimal> sourceRates = new ArrayList<>();
            BigDecimal sum = BigDecimal.ZERO;
            int count = 0;

            for (Map<String, BigDecimal> rates : ratesList) {
                if (rates.containsKey(targetCurrency)) {
                    BigDecimal rate = rates.get(targetCurrency);
                    sourceRates.add(rate);
                    sum = sum.add(rate);
                    count++;
                }
            }

            if (count > 0) {
                BigDecimal averageRate = sum.divide(BigDecimal.valueOf(count), 8, BigDecimal.ROUND_HALF_UP);
                BigDecimal finalRate = averageRate.multiply(BigDecimal.ONE.add(markup));

                ForexRate forexRate = new ForexRate(baseCurrency, targetCurrency, averageRate, 
                                                   finalRate, markup, sourceRates);
                forexRateRepository.save(forexRate);
                
                logger.info("Saved aggregated rate for {}-{}: {} (final: {})", 
                           baseCurrency, targetCurrency, averageRate, finalRate);
            } else {
                logger.warn("No rates found for {}-{}", baseCurrency, targetCurrency);
            }
            
        } catch (Exception e) {
            logger.error("Error aggregating rate for {}-{}: {}", baseCurrency, targetCurrency, e.getMessage(), e);
        }
        
        return CompletableFuture.completedFuture(null);
    }

    public List<ForexRateResponse> getCurrentRates() {
        List<ForexRateResponse> responses = new ArrayList<>();
        
        for (String pair : currencyPairs) {
            Optional<ForexRate> latestRate = forexRateRepository.findLatestByCurrencyPair(pair);
            if (latestRate.isPresent()) {
                responses.add(convertToResponse(latestRate.get()));
            }
        }
        
        return responses;
    }

    public Optional<ForexRateResponse> getCurrentRate(String currencyPair) {
        if (!currencyPairs.contains(currencyPair)) {
            throw new UnsupportedCurrencyPairException(
                "Currency pair '" + currencyPair + "' is not supported. " +
                "Supported pairs: " + currencyPairs);
        }
        return forexRateRepository.findLatestByCurrencyPair(currencyPair)
                .map(this::convertToResponse);
    }

    public List<ForexRateResponse> getHistoricalRates(String currencyPair, LocalDateTime startDate, LocalDateTime endDate) {
        if (currencyPair != null && !currencyPair.isEmpty()) {
            return forexRateRepository.findByCurrencyPairOrderByCreatedAtDesc(currencyPair, PageRequest.of(0, 100))
                    .stream()
                    .filter(rate -> rate.getCreatedAt().isAfter(startDate) && rate.getCreatedAt().isBefore(endDate))
                    .map(this::convertToResponse)
                    .collect(Collectors.toList());
        } else {
            return forexRateRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(startDate, endDate)
                    .stream()
                    .map(this::convertToResponse)
                    .collect(Collectors.toList());
        }
    }

    public List<String> getSupportedCurrencyPairs() {
        return new ArrayList<>(currencyPairs);
    }

    private ForexRateResponse convertToResponse(ForexRate forexRate) {
        return new ForexRateResponse(
            forexRate.getCurrencyPair(),
            forexRate.getBaseCurrency(),
            forexRate.getTargetCurrency(),
            forexRate.getFinalRate(),
            forexRate.getMarkup(),
            forexRate.getCreatedAt()
        );
    }
}