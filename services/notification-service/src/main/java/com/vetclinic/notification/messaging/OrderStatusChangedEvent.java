package com.vetclinic.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

// Sự kiện đơn hàng đổi trạng thái, khớp với bản bên order-service
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderStatusChangedEvent(UUID orderId, String orderCode, UUID customerUserId, String customerEmail,
                                      String recipientName, String status, String paymentMethod,
                                      BigDecimal total, String cancelReason, boolean refundNeeded,
                                      boolean byCustomer) {
}
