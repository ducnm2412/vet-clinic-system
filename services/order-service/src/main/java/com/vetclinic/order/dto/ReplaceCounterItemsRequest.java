package com.vetclinic.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// Thay toàn bộ sản phẩm trên hoá đơn quầy đang chờ thu
public record ReplaceCounterItemsRequest(
        @Valid @NotNull @Size(max = 50) List<CounterInvoiceRequest.Line> items
) {
}
