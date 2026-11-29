package com.vetclinic.pet.dto;

import com.vetclinic.pet.domain.PetGender;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

// Thông tin thú cưng trả về cho frontend và các service khác
public record PetResponse(
        UUID id,
        UUID ownerUserId,
        String name,
        String species,
        String breed,
        PetGender gender,
        LocalDate dateOfBirth,
        BigDecimal weightKg,
        // Dị ứng, null khi chủ nuôi chưa khai
        String allergies,
        String notes,
        // Đường dẫn ảnh kèm phiên bản, null khi chưa có ảnh
        String photoUrl,
        Instant createdAt,
        Instant updatedAt
) {
}
