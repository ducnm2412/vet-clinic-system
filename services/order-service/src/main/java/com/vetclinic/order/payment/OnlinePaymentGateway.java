package com.vetclinic.order.payment;

import com.vetclinic.order.domain.Order;

import java.util.Map;
import java.util.Optional;

// Giao diện chung cho các cổng thanh toán online
public interface OnlinePaymentGateway {

    // Tạo link thanh toán cho đơn với mã giao dịch và IP của khách
    String buildPaymentUrl(Order order, String txnRef, String clientIp);

    // Kiểm chữ ký kết quả cổng báo về rồi trả kết quả, sai thì ném lỗi
    GatewayResult verifyCallback(Map<String, String> params);

    // Hỏi cổng trạng thái thật của giao dịch, rỗng nếu không có hoặc không hỗ trợ
    default Optional<GatewayResult> queryTransaction(Order order) {
        return Optional.empty();
    }

    // Hoàn toàn bộ tiền đơn qua cổng, rỗng nếu cổng không hỗ trợ hoàn tự động
    default Optional<RefundResult> refund(Order order) {
        return Optional.empty();
    }
}
