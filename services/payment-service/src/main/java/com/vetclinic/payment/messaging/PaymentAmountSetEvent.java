package com.vetclinic.payment.messaging;

import java.math.BigDecimal;
import java.util.UUID;

// Sự kiện phát khi nhân viên đã chốt số tiền của khoản khám
public record PaymentAmountSetEvent(UUID paymentId, UUID customerUserId, BigDecimal amount) {
}
