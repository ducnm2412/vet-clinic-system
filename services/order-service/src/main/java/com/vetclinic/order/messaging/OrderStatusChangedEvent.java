package com.vetclinic.order.messaging;

import java.math.BigDecimal;
import java.util.UUID;

// Sự kiện đơn đổi trạng thái để báo cho khách
public record OrderStatusChangedEvent(UUID orderId, String orderCode, UUID customerUserId, String customerEmail,
                                      String recipientName, String status, String paymentMethod,
                                      BigDecimal total, String cancelReason, boolean refundNeeded,
                                      boolean byCustomer) {
}
