package com.vetclinic.order.service;

import com.vetclinic.order.domain.Order;
import com.vetclinic.order.dto.PaymentResultResponse.Outcome;
import com.vetclinic.order.payment.GatewayQueryException;
import com.vetclinic.order.payment.GatewayResult;
import com.vetclinic.order.payment.OnlinePaymentGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

// Xử lý đơn online quá hạn: hỏi cổng xem khách thật sự chưa trả rồi mới huỷ
// Không dùng transaction để lời gọi mạng không giữ khoá dòng
@Slf4j
@Service
@RequiredArgsConstructor
public class ExpiredOnlineOrderProcessor {

    // Cổng không trả lời quá thời gian này sau hạn thì huỷ đơn
    static final Duration GATEWAY_PATIENCE = Duration.ofHours(24);

    private final OrderService orderService;
    private final OnlinePaymentService onlinePaymentService;
    private final ObjectProvider<OnlinePaymentGateway> gatewayProvider;

    // Trả về true nếu đơn vừa bị huỷ
    public boolean process(UUID orderId) {
        Optional<Order> candidate = orderService.findExpiredUnpaidOnlineOrder(orderId);
        if (candidate.isEmpty()) {
            return false; // Đơn không còn thuộc diện quá hạn
        }
        Order order = candidate.get();

        OnlinePaymentGateway gateway = gatewayProvider.getIfAvailable();
        if (gateway != null && order.getGatewayTxnRef() != null) {
            try {
                Optional<GatewayResult> remote = gateway.queryTransaction(order);
                if (remote.isPresent() && remote.get().success()) {
                    Outcome outcome = onlinePaymentService.recordGatewayResult(remote.get()).outcome();
                    if (outcome == Outcome.PAID || outcome == Outcome.ALREADY_PAID) {
                        log.warn("Đơn {} quá hạn nhưng cổng cho biết khách ĐÃ trả (thông báo bị lỡ) — ghi nhận đã thanh toán, không huỷ",
                                order.getOrderCode());
                        return false;
                    }
                    // Cổng báo trả nhưng không ghi nhận được thì vẫn đi tiếp tới huỷ
                }
            } catch (GatewayQueryException e) {
                boolean waitedLongEnough = order.getPaymentExpiresAt() != null
                        && order.getPaymentExpiresAt().isBefore(Instant.now().minus(GATEWAY_PATIENCE));
                if (!waitedLongEnough) {
                    // Chưa biết khách đã trả hay chưa, để lượt sau hỏi lại
                    log.warn("Chưa hỏi được cổng về đơn quá hạn {} ({}), thử lại ở lượt sau",
                            order.getOrderCode(), e.getMessage());
                    return false;
                }
                log.error("Cổng không trả lời hơn {} giờ cho đơn {}, huỷ đơn quá hạn", GATEWAY_PATIENCE.toHours(),
                        order.getOrderCode(), e);
            }
        }
        return orderService.cancelExpiredUnpaidOrder(orderId);
    }
}
