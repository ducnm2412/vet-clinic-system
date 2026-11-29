package com.vetclinic.product.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

// Một dòng thuốc trong yêu cầu tạo đơn mẫu
public record PrescriptionTemplateItemRequest(
        @NotNull UUID medicationId,
        @NotBlank @Size(max = 100) String dosage,
        @NotBlank @Size(max = 100) String frequency,
        @Min(1) Integer durationDays,
        String notes
) {
}
