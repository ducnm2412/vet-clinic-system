package com.vetclinic.pet.messaging;

import java.util.UUID;

// Sự kiện payment-service phát khi khách đã thanh toán đơn thuốc
public record PaymentCompletedEvent(UUID paymentId, UUID medicalRecordId, UUID appointmentId) {
}
