package com.vetclinic.order.dto;

import com.vetclinic.order.domain.PaymentStatus;

import java.util.UUID;

// Kết quả xử lý một thông báo thanh toán từ cổng
public record PaymentResultResponse(
        Outcome outcome,
        UUID orderId,
        String orderCode,
        PaymentStatus paymentStatus
) {

    public enum Outcome {
        // Vừa ghi nhận đã trả tiền
        PAID,
        // Đơn đã được ghi nhận trả từ trước
        ALREADY_PAID,
        // Trả không thành công, khách có thể trả lại
        FAILED,
        // Không tìm thấy đơn mang mã giao dịch này
        UNKNOWN_TRANSACTION,
        // Số tiền cổng báo khác tổng đơn
        AMOUNT_MISMATCH
    }
}
