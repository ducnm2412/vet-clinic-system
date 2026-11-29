package com.vetclinic.pet.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

// Dữ liệu lập bệnh án, kiểm tra hợp lệ cả từng dòng thuốc trong đơn
public record MedicalRecordRequest(
        @NotBlank String diagnosis,
        String treatment,
        String notes,
        List<@Valid PrescriptionItemRequest> prescriptionItems
) {
}
