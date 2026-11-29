package com.vetclinic.order.payment;

// Kết quả từ cổng sai chữ ký nên không được tin
public class InvalidGatewaySignatureException extends RuntimeException {

    public InvalidGatewaySignatureException(String message) {
        super(message);
    }
}
