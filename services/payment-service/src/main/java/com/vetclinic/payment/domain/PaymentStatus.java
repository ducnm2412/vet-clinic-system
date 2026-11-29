package com.vetclinic.payment.domain;

public enum PaymentStatus {
    // Vừa tạo, chờ nhân viên nhập số tiền
    PENDING_AMOUNT,
    // Đã có số tiền, chờ khách thanh toán
    PENDING_PAYMENT,
    // Đã thanh toán xong
    COMPLETED,
    // Đã huỷ, không tính là đã thanh toán
    CANCELLED
}
