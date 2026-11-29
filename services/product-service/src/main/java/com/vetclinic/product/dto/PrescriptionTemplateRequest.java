package com.vetclinic.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

// Dữ liệu tạo hoặc sửa đơn mẫu, danh sách thuốc có thể rỗng
public record PrescriptionTemplateRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank String diagnosis,
        String treatment,
        String notes,
        @Valid @Size(max = 30) List<PrescriptionTemplateItemRequest> items
) {
}
