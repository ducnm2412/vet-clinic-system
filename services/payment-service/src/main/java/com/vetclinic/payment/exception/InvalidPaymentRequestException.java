package com.vetclinic.payment.exception;

// Lỗi khi nội dung yêu cầu thanh toán không hợp lệ
public class InvalidPaymentRequestException extends RuntimeException {

    public InvalidPaymentRequestException(String message) {
        super(message);
    }
}
