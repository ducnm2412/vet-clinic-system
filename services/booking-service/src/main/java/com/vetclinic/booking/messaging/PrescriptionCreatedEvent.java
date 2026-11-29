package com.vetclinic.booking.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

// Sự kiện bệnh án mới từ pet-service, chỉ cần mã lịch hẹn
@JsonIgnoreProperties(ignoreUnknown = true)
public record PrescriptionCreatedEvent(UUID appointmentId) {
}
