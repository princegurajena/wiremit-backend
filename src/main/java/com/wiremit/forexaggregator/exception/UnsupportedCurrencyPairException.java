package com.wiremit.forexaggregator.exception;

public class UnsupportedCurrencyPairException extends RuntimeException {
    public UnsupportedCurrencyPairException(String message) {
        super(message);
    }
}
