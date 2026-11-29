package com.vetclinic.booking.dto;

import java.util.UUID;

// Bản sao dữ liệu bác sĩ từ profile-service, dùng để tự sinh slot
public record DoctorSummaryResponse(
        UUID id,
        UUID userId,
        String fullName,
        String specialty,
        String bio,
        Integer yearsOfExperience
) {
}
