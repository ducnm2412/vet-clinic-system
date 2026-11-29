package com.vetclinic.order.exception;

// Không đọc được khoản khám từ payment-service, trả 503
public class PaymentServiceUnavailableException extends RuntimeException {

    public PaymentServiceUnavailableException(Throwable cause) {
        super("Chưa lấy được khoản khám từ dịch vụ thanh toán, thử lại sau ít phút", cause);
    }
}
