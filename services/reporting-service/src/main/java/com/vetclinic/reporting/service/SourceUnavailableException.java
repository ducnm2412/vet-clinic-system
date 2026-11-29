package com.vetclinic.reporting.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

// Nguồn số liệu duy nhất không trả lời, trả 503
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class SourceUnavailableException extends RuntimeException {

    public SourceUnavailableException(String message) {
        super(message);
    }
}
