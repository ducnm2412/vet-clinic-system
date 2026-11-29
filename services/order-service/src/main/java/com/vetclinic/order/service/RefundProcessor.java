package com.vetclinic.order.service;

import com.vetclinic.order.domain.Order;
import com.vetclinic.order.domain.RefundStatus;
import com.vetclinic.order.payment.GatewayQueryException;
import com.vetclinic.order.payment.OnlinePaymentGateway;
import com.vetclinic.order.payment.RefundResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * Hoàn tiền tự động một đơn đang chờ hoàn (PENDING): gọi API hoàn của cổng thanh toán đang bật.
 *
 * Kết quả:
 * - cổng hoàn được → REFUNDED;
 * - cổng không hỗ trợ hoàn (giả lập, QR), không có cổng nào bật, hoặc hoàn tự động bị tắt → MANUAL_REQUIRED;
 * - cổng từ chối hẳn → FAILED;
 * - lỗi tạm thời (mạng, cổng bận) → lượt sau thử lại, quá {@link RefundService#MAX_ATTEMPTS} lần → FAILED.
 * MANUAL_REQUIRED / FAILED thì quản trị viên hoàn tay rồi bấm "Đã hoàn tiền" (hoặc cho thử lại).
 *
 * Cố ý KHÔNG @Transactional — giống ExpiredOnlineOrderProcessor: lời gọi mạng không nằm trong transaction giữ khoá.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundProcessor {

    private final RefundService refundService;
    private final ObjectProvider<OnlinePaymentGateway> gatewayProvider;

    @Value("${order.refund.auto-enabled:true}")
    private boolean autoRefundEnabled = true;

    void setAutoRefundEnabled(boolean enabled) {
        this.autoRefundEnabled = enabled;
    }

    public void process(UUID orderId) {
        Optional<Order> candidate = refundService.findPending(orderId);
        if (candidate.isEmpty()) {
            return;
        }
        Order order = candidate.get();

        if (!autoRefundEnabled) {
            refundService.markNeedsManual(orderId, RefundStatus.MANUAL_REQUIRED, "Hoàn tiền tự động đang tắt");
            return;
        }
        OnlinePaymentGateway gateway = gatewayProvider.getIfAvailable();
        if (gateway == null) {
            refundService.markNeedsManual(orderId, RefundStatus.MANUAL_REQUIRED,
                    "Không có cổng thanh toán nào đang bật");
            return;
        }

        try {
            Optional<RefundResult> result = gateway.refund(order);
            if (result.isEmpty()) {
                refundService.markNeedsManual(orderId, RefundStatus.MANUAL_REQUIRED,
                        "Cổng thanh toán đang dùng không hỗ trợ hoàn tiền tự động");
            } else if (result.get().success()) {
                refundService.markAutoRefunded(orderId, result.get().reference());
            } else {
                refundService.markNeedsManual(orderId, RefundStatus.FAILED, result.get().message());
            }
        } catch (GatewayQueryException e) {
            log.warn("Chưa hoàn được tiền đơn {}: {}", order.getOrderCode(), e.getMessage());
            refundService.recordAttemptFailure(orderId, e.getMessage());
        }
    }
}
