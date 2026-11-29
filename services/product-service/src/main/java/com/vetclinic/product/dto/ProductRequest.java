package com.vetclinic.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductRequest(
        @NotNull UUID categoryId,
        @NotBlank @Size(max = 64) String sku,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 5000) String description,
        @NotNull @DecimalMin("0.0") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotBlank @Size(max = 30) String unit,
        @Size(max = 500) String imageUrl,
        // Tồn kho ban đầu, chỉ dùng khi tạo mới
        @PositiveOrZero Integer initialStock,
        @PositiveOrZero Integer lowStockThreshold,
        Boolean active
) {
}
