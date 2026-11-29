package com.vetclinic.order.messaging;

import java.util.UUID;

// Sự kiện payment-service báo khoản khám đã thu xong
public record PaymentCompletedEvent(UUID paymentId, UUID medicalRecordId, UUID appointmentId) {
}
