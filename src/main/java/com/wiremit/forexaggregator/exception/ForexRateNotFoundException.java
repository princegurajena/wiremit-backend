package com.wiremit.forexaggregator.exception;

public class ForexRateNotFoundException extends RuntimeException {
    public ForexRateNotFoundException(String message) {
        super(message);
    }

    public ForexRateNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}