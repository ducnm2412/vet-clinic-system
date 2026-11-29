package com.vetclinic.product.messaging;

import java.util.List;
import java.util.UUID;

// Sự kiện đơn hàng thành công do order-service phát
public record OrderCompletedEvent(UUID orderId, List<Line> lines) {

    public record Line(UUID productId, int quantity) {
    }
}
