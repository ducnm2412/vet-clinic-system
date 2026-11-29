package com.vetclinic.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

// Yêu cầu trừ kho cho một đơn hàng
public record StockDeductionRequest(
        @NotNull UUID orderId,
        @NotEmpty @Valid List<Line> lines
) {
    public record Line(@NotNull UUID productId, @NotNull @Min(1) Integer quantity) {
    }
}
