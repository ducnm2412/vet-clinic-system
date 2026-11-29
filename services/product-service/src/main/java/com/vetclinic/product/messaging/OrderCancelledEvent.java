package com.vetclinic.product.messaging;

import java.util.List;
import java.util.UUID;

// Sự kiện đơn hàng đã trừ kho bị huỷ
public record OrderCancelledEvent(UUID orderId, List<Line> lines) {

    public record Line(UUID productId, int quantity) {
    }
}
