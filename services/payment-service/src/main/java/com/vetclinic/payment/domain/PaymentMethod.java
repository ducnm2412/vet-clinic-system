package com.vetclinic.payment.domain;

public enum PaymentMethod {
    // Tiền mặt tại quầy, nhân viên xác nhận
    CASH,
    // Chuyển khoản ngân hàng, nhân viên đối soát rồi xác nhận
    BANK_TRANSFER,
    // Quẹt thẻ tại quầy
    CARD
}
