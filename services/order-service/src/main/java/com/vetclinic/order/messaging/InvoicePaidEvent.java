package com.vetclinic.order.messaging;

import java.util.UUID;

// Sự kiện hoá đơn quầy có gộp khoản khám đã thu tiền
public record InvoicePaidEvent(UUID orderId, UUID examPaymentId, String method) {
}
