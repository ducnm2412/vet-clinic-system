package com.vetclinic.payment.messaging;

import java.util.UUID;

// Sự kiện phát khi khoản thu đã thanh toán xong, pet-service nghe để đóng đơn thuốc
public record PaymentCompletedEvent(UUID paymentId, UUID medicalRecordId, UUID appointmentId) {
}
