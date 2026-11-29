package com.vetclinic.order.payment;

import com.vetclinic.order.domain.Order;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

// Cổng chuyển khoản qua mã QR, nhân viên đối chiếu rồi xác nhận thủ công
// Không nhận kết quả qua callback công khai vì không có chữ ký
@Component
@ConditionalOnProperty(name = "order.qr-gateway.enabled", havingValue = "true")
public class QrTransferGateway implements OnlinePaymentGateway {

    private final String pageUrl;

    public QrTransferGateway(@Value("${order.qr-gateway.page-url:/pay/qr}") String pageUrl) {
        this.pageUrl = pageUrl;
    }

    @Override
    public String buildPaymentUrl(Order order, String txnRef, String clientIp) {
        char separator = pageUrl.contains("?") ? '&' : '?';
        return pageUrl + separator + "orderId="
                + URLEncoder.encode(order.getId().toString(), StandardCharsets.UTF_8);
    }

    @Override
    public GatewayResult verifyCallback(Map<String, String> params) {
        throw new InvalidGatewaySignatureException(
                "Cổng chuyển khoản QR không nhận kết quả từ bên ngoài, nhân viên xác nhận trên trang quản lý");
    }
}
