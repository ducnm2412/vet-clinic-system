package com.vetclinic.order.messaging;

import java.util.List;
import java.util.UUID;

// Sự kiện đơn đã chốt bán, phải khớp cấu trúc bên product-service
public record OrderCompletedEvent(UUID orderId, List<Line> lines) {

    public record Line(UUID productId, int quantity) {
    }
}
