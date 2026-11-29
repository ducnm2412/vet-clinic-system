package com.vetclinic.order.payment;

import org.springframework.stereotype.Component;

import java.util.List;

// Dừng khởi động nếu bật nhiều hơn một cổng thanh toán online
@Component
public class OnlineGatewayExclusivityCheck {

    public OnlineGatewayExclusivityCheck(List<OnlinePaymentGateway> gateways) {
        if (gateways.size() > 1) {
            throw new IllegalStateException("Chỉ được bật một cổng thanh toán online, đang bật: "
                    + gateways.stream().map(g -> g.getClass().getSimpleName()).toList()
                    + ". Chỉ để một trong order.mock-gateway.enabled, order.vnpay.enabled, order.qr-gateway.enabled là true.");
        }
    }
}
