package com.vetclinic.order.domain;

// Trạng thái hoàn tiền cho đơn online đã trả mà bị huỷ
public enum RefundStatus {

    // Chờ job gọi cổng hoàn tiền tự động
    PENDING,

    // Đã hoàn tiền xong
    REFUNDED,

    // Hoàn tự động thất bại, cần quản trị viên xử lý
    FAILED,

    // Cổng không hỗ trợ hoàn tự động, phải hoàn tay
    MANUAL_REQUIRED
}
