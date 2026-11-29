package com.vetclinic.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

// Sự kiện có đơn hàng chờ xác nhận, khớp với bản bên order-service
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderPlacedEvent(UUID orderId, String orderCode, BigDecimal total, int itemCount,
                               String paymentMethod, String recipientName, UUID assignedStaffId,
                               String assignedStaffName) {
}
