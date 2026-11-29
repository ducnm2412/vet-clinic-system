package com.vetclinic.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record CartItemResponse(
        UUID productId,
        String sku,
        String name,
        String unit,
        BigDecimal price,
        Integer quantity,
        BigDecimal lineTotal,
        // Sản phẩm còn bán và còn đủ hàng hay không
        Boolean available,
        String unavailableReason
) {
}
