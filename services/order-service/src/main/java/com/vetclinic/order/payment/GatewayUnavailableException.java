package com.vetclinic.order.payment;

// Chưa bật cổng thanh toán online nào
public class GatewayUnavailableException extends RuntimeException {

    public GatewayUnavailableException() {
        super("Thanh toán online hiện chưa khả dụng, vui lòng chọn thanh toán khi nhận hàng");
    }
}
