package com.vetclinic.order.messaging;

import java.math.BigDecimal;
import java.util.UUID;

// Sự kiện payment-service báo đã lưu số tiền của khoản khám
public record PaymentAmountSetEvent(UUID paymentId, UUID customerUserId, BigDecimal amount) {
}
