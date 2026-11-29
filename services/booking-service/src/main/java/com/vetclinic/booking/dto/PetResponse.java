package com.vetclinic.booking.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

// Bản sao dữ liệu thú cưng từ pet-service
// ownerUserId dùng để đối chiếu chủ khi lễ tân đặt lịch hộ
public record PetResponse(
        UUID id,
        UUID ownerUserId,
        String name,
        String species,
        String breed,
        String gender,
        LocalDate dateOfBirth,
        BigDecimal weightKg,
        // Dị ứng cần hiện trên màn hình khám của bác sĩ
        String allergies,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
}
