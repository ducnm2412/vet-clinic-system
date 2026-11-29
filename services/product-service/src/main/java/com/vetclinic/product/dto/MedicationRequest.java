package com.vetclinic.product.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

// Dữ liệu tạo hoặc sửa thuốc, trường để trống thì giữ nguyên
public record MedicationRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 50) String unit,
        String caution,
        Boolean active,
        @DecimalMin(value = "0", message = "Đơn giá không được âm")
        @DecimalMax(value = "9999999999", message = "Đơn giá quá lớn")
        BigDecimal unitPrice
) {
    // Hàm tạo không kèm giá
    public MedicationRequest(String name, String unit, String caution, Boolean active) {
        this(name, unit, caution, active, null);
    }
}
