package com.wiremit.forexaggregator.controller;

import com.wiremit.forexaggregator.dto.ForexRateResponse;
import com.wiremit.forexaggregator.service.ForexRateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api")
public class ForexRateController {

    @Autowired
    private ForexRateService forexRateService;

    @GetMapping("/rates")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<List<ForexRateResponse>> getCurrentRates() {
        List<ForexRateResponse> rates = forexRateService.getCurrentRates();
        return ResponseEntity.ok(rates);
    }

    @GetMapping("/rates/{currency}")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<ForexRateResponse> getCurrentRateForCurrency(@PathVariable String currency) {
        Optional<ForexRateResponse> rate = forexRateService.getCurrentRate(currency);
        
        if (rate.isPresent()) {
            return ResponseEntity.ok(rate.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/historical/rates")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<List<ForexRateResponse>> getHistoricalRates(
            @RequestParam(required = false) String currencyPair,
            @RequestParam(required = false) 
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) 
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        if (startDate == null) {
            startDate = LocalDateTime.now().minusDays(30);
        }
        if (endDate == null) {
            endDate = LocalDateTime.now();
        }
        
        List<ForexRateResponse> historicalRates = forexRateService.getHistoricalRates(
                currencyPair, startDate, endDate);
        
        return ResponseEntity.ok(historicalRates);
    }

    @GetMapping("/supported-pairs")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<List<String>> getSupportedCurrencyPairs() {
        List<String> pairs = forexRateService.getSupportedCurrencyPairs();
        return ResponseEntity.ok(pairs);
    }

    @PostMapping("/rates/refresh")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> refreshRates() {
        forexRateService.refreshAllRates();
        return ResponseEntity.ok("Rate refresh initiated");
    }
}