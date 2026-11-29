package com.vetclinic.payment.messaging;

import java.util.UUID;

// Sự kiện hoá đơn tại quầy đã thu tiền do order-service phát
public record InvoicePaidEvent(UUID orderId, UUID examPaymentId, String method) {
}
