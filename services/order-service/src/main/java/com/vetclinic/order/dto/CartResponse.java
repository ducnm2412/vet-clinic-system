package com.vetclinic.order.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(
        List<CartItemResponse> items,
        Integer totalItems,
        BigDecimal subtotal,
        // Bằng false khi có dòng không mua được
        Boolean checkoutable
) {
}
