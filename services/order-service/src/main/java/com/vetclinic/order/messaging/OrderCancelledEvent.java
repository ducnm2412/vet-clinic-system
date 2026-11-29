package com.vetclinic.order.messaging;

import java.util.List;
import java.util.UUID;

// Sự kiện đơn bị huỷ sau khi đã trừ kho, để hoàn hàng về kho
public record OrderCancelledEvent(UUID orderId, List<Line> lines) {

    public record Line(UUID productId, int quantity) {
    }
}
