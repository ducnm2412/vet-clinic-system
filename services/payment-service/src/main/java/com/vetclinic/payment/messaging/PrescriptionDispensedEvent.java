package com.vetclinic.payment.messaging;

import java.util.List;
import java.util.UUID;

// Sự kiện thuốc đã phát cho khách, để product-service trừ kho thuốc
public record PrescriptionDispensedEvent(UUID paymentId, List<Line> lines) {

    public record Line(String medicationName, int quantity) {
    }
}
