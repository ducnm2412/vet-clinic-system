package com.vetclinic.product.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.UUID;

// Sự kiện thuốc đã phát theo phiếu thu do payment-service gửi
@JsonIgnoreProperties(ignoreUnknown = true)
public record PrescriptionDispensedEvent(UUID paymentId, List<Line> lines) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Line(String medicationName, Integer quantity) {
    }
}
