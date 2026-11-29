package com.vetclinic.pet.dto;

import com.vetclinic.pet.domain.PrescriptionStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

// Bệnh án trả về kèm thú cưng, chủ nuôi và bác sĩ để không phải hỏi thêm service khác
public record MedicalRecordResponse(
        UUID id,
        UUID appointmentId,
        UUID petId,
        UUID customerUserId,
        UUID doctorUserId,
        String diagnosis,
        String treatment,
        String notes,
        PrescriptionStatus status,
        List<PrescriptionItemResponse> prescriptionItems,
        Instant createdAt,
        Instant updatedAt
) {
}
