package com.vetclinic.order.payment;

// Không xác định được trạng thái giao dịch ở cổng nên chưa được huỷ đơn
public class GatewayQueryException extends RuntimeException {

    public GatewayQueryException(String message) {
        super(message);
    }

    public GatewayQueryException(String message, Throwable cause) {
        super(message, cause);
    }
}
