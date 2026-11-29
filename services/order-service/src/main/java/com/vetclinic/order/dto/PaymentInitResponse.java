package com.vetclinic.order.dto;

import java.time.Instant;
import java.util.UUID;

// Link thanh toán kèm hạn trả của đơn
public record PaymentInitResponse(UUID orderId, String paymentUrl, Instant expiresAt) {
}
