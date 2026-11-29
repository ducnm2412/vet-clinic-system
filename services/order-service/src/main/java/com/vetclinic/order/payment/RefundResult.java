package com.vetclinic.order.payment;

// Kết quả cổng trả lời yêu cầu hoàn tiền
public record RefundResult(boolean success, String reference, String message) {
}
