package com.vetclinic.order.domain;

public enum PaymentMethod {
    // Thanh toán khi nhận hàng
    COD,

    // Trả trước qua cổng thanh toán online
    ONLINE,

    // Tiền mặt tại quầy, chỉ nhân viên chọn được
    CASH,

    // Chuyển khoản do nhân viên đối chiếu, chỉ nhân viên chọn được
    BANK_TRANSFER
}
