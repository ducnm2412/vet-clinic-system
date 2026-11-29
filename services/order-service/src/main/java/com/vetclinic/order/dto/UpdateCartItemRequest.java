package com.vetclinic.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateCartItemRequest(
        // Số lượng tối thiểu là 1, muốn bỏ sản phẩm thì dùng DELETE
        @NotNull @Min(1) Integer quantity
) {
}
