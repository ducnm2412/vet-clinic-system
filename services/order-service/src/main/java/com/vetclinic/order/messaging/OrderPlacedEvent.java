package com.vetclinic.order.messaging;

import java.math.BigDecimal;
import java.util.UUID;

// Sự kiện có đơn mới chờ nhân viên xác nhận, gửi cho notification-service
public record OrderPlacedEvent(UUID orderId, String orderCode, BigDecimal total, int itemCount,
                               String paymentMethod, String recipientName, UUID assignedStaffId,
                               String assignedStaffName) {
}
