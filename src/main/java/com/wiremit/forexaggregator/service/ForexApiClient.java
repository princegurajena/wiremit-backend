package com.wiremit.forexaggregator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Service
public class ForexApiClient {

    private static final Logger logger = LoggerFactory.getLogger(ForexApiClient.class);
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${forex.api.exchangerate-api.url:https://api.exchangerate-api.com/v4/latest}")
    private String exchangeRateApiUrl;

    @Value("${forex.api.fixer.url:http://data.fixer.io/api/latest}")
    private String fixerApiUrl;

    @Value("${forex.api.fixer.key:}")
    private String fixerApiKey;

    @Value("${forex.api.currencylayer.url:http://api.currencylayer.com/live}")
    private String currencyLayerApiUrl;

    @Value("${forex.api.currencylayer.key:}")
    private String currencyLayerApiKey;

    @Value("${forex.api.timeout-ms:10000}")
    private long apiTimeoutMs;

    public ForexApiClient(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(1024 * 1024))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Fetches rates from ExchangeRate-API v4 (free, no key required).
     * Response format: {"rates": {"GBP": 0.79, "ZAR": 18.5, ...}}
     */
    @Retryable(value = {Exception.class},
           maxAttemptsExpression = "${forex.api.retry.max-attempts:3}",
           backoff = @Backoff(delayExpression = "${forex.api.retry.backoff-ms:1000}"))
    public Map<String, BigDecimal> fetchRatesFromExchangeRateApi(String baseCurrency) {
        Map<String, BigDecimal> rates = new HashMap<>();

        try {
            String url = exchangeRateApiUrl + "/" + baseCurrency;

            String response = webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(apiTimeoutMs))
                    .block();

            JsonNode jsonNode = objectMapper.readTree(response);
            JsonNode ratesNode = jsonNode.get("rates");

            if (ratesNode != null) {
                if (ratesNode.has("USD")) rates.put("USD", BigDecimal.valueOf(ratesNode.get("USD").asDouble()));
                if (ratesNode.has("GBP")) rates.put("GBP", BigDecimal.valueOf(ratesNode.get("GBP").asDouble()));
                if (ratesNode.has("ZAR")) rates.put("ZAR", BigDecimal.valueOf(ratesNode.get("ZAR").asDouble()));
            }

            logger.info("Successfully fetched rates from ExchangeRate API for base {}: {}", baseCurrency, rates);

        } catch (WebClientResponseException e) {
            logger.warn("ExchangeRate API error for {}: {} - {}", baseCurrency, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            logger.error("Error fetching rates from ExchangeRate API for {}: {}", baseCurrency, e.getMessage());
        }

        return rates;
    }

    /**
     * Fetches rates from Fixer API.
     * Free tier is locked to EUR as base; cross-rates are derived for any requested base currency.
     * Response format: {"success": true, "base": "EUR", "rates": {"USD": 1.08, "GBP": 0.86, "ZAR": 19.5}}
     */
    @Retryable(value = {Exception.class},
           maxAttemptsExpression = "${forex.api.retry.max-attempts:3}",
           backoff = @Backoff(delayExpression = "${forex.api.retry.backoff-ms:1000}"))
    public Map<String, BigDecimal> fetchRatesFromFixer(String baseCurrency) {
        Map<String, BigDecimal> rates = new HashMap<>();

        if (fixerApiKey == null || fixerApiKey.isEmpty()) {
            logger.warn("Fixer API key not configured (set FIXER_API_KEY), skipping Fixer API call");
            return rates;
        }

        try {
            String url = fixerApiUrl + "?access_key=" + fixerApiKey + "&symbols=USD,GBP,ZAR";

            String response = webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(apiTimeoutMs))
                    .block();

            JsonNode jsonNode = objectMapper.readTree(response);

            if (!jsonNode.path("success").asBoolean(false)) {
                logger.warn("Fixer API returned error: {}", jsonNode.path("error").path("info").asText());
                return rates;
            }

            JsonNode ratesNode = jsonNode.get("rates");
            if (ratesNode != null) {
                // Free tier always returns EUR as base; derive cross-rates for the requested base
                Map<String, BigDecimal> eurRates = new HashMap<>();
                eurRates.put("EUR", BigDecimal.ONE);
                if (ratesNode.has("USD")) eurRates.put("USD", BigDecimal.valueOf(ratesNode.get("USD").asDouble()));
                if (ratesNode.has("GBP")) eurRates.put("GBP", BigDecimal.valueOf(ratesNode.get("GBP").asDouble()));
                if (ratesNode.has("ZAR")) eurRates.put("ZAR", BigDecimal.valueOf(ratesNode.get("ZAR").asDouble()));

                rates = deriveCrossRates(eurRates, baseCurrency);
            }

            logger.info("Successfully fetched rates from Fixer API for base {}: {}", baseCurrency, rates);

        } catch (WebClientResponseException e) {
            logger.warn("Fixer API error for {}: {} - {}", baseCurrency, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            logger.error("Error fetching rates from Fixer API for {}: {}", baseCurrency, e.getMessage());
        }

        return rates;
    }

    /**
     * Fetches rates from CurrencyLayer API.
     * Free tier is locked to USD as source; cross-rates are derived for any requested base currency.
     * Response format: {"success": true, "source": "USD", "quotes": {"USDGBP": 0.79, "USDZAR": 18.5}}
     */
    @Retryable(value = {Exception.class},
           maxAttemptsExpression = "${forex.api.retry.max-attempts:3}",
           backoff = @Backoff(delayExpression = "${forex.api.retry.backoff-ms:1000}"))
    public Map<String, BigDecimal> fetchRatesFromCurrencyLayer(String baseCurrency) {
        Map<String, BigDecimal> rates = new HashMap<>();

        if (currencyLayerApiKey == null || currencyLayerApiKey.isEmpty()) {
            logger.warn("CurrencyLayer API key not configured (set CURRENCY_LAYER_API_KEY), skipping CurrencyLayer API call");
            return rates;
        }

        try {
            // Always fetch USD-based quotes; derive cross-rates from these
            String url = currencyLayerApiUrl + "?access_key=" + currencyLayerApiKey + "&currencies=USD,GBP,ZAR";

            String response = webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(apiTimeoutMs))
                    .block();

            JsonNode jsonNode = objectMapper.readTree(response);

            if (!jsonNode.path("success").asBoolean(false)) {
                logger.warn("CurrencyLayer API returned error: {}", jsonNode.path("error").path("info").asText());
                return rates;
            }

            JsonNode quotesNode = jsonNode.get("quotes");
            if (quotesNode != null) {
                // Free tier returns USD as source; derive cross-rates for the requested base
                Map<String, BigDecimal> usdRates = new HashMap<>();
                usdRates.put("USD", BigDecimal.ONE);
                if (quotesNode.has("USDGBP")) usdRates.put("GBP", BigDecimal.valueOf(quotesNode.get("USDGBP").asDouble()));
                if (quotesNode.has("USDZAR")) usdRates.put("ZAR", BigDecimal.valueOf(quotesNode.get("USDZAR").asDouble()));

                rates = deriveCrossRates(usdRates, baseCurrency);
            }

            logger.info("Successfully fetched rates from CurrencyLayer API for base {}: {}", baseCurrency, rates);

        } catch (WebClientResponseException e) {
            logger.warn("CurrencyLayer API error for {}: {} - {}", baseCurrency, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            logger.error("Error fetching rates from CurrencyLayer API for {}: {}", baseCurrency, e.getMessage());
        }

        return rates;
    }

    /**
     * Derives cross-rates from a set of pivot-based rates.
     * Example: pivotRates = {USD:1, GBP:0.79, ZAR:18.5} with pivotBase=EUR
     * For targetBase="USD": result = {USD:1/1=1, GBP:0.79/1=0.79, ZAR:18.5/1=18.5}
     * For targetBase="ZAR": result = {USD:1/18.5, GBP:0.79/18.5, ZAR:1}
     */
    private Map<String, BigDecimal> deriveCrossRates(Map<String, BigDecimal> pivotRates, String targetBase) {
        Map<String, BigDecimal> result = new HashMap<>();
        BigDecimal pivotToBase = pivotRates.get(targetBase);

        if (pivotToBase == null || pivotToBase.compareTo(BigDecimal.ZERO) == 0) {
            logger.warn("Cannot derive cross-rates: missing or zero pivot rate for base currency {}", targetBase);
            return result;
        }

        for (Map.Entry<String, BigDecimal> entry : pivotRates.entrySet()) {
            result.put(entry.getKey(),
                    entry.getValue().divide(pivotToBase, 8, BigDecimal.ROUND_HALF_UP));
        }

        return result;
    }
}
