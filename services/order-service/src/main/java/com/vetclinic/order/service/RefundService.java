package com.vetclinic.order.service;

import com.vetclinic.order.domain.Order;
import com.vetclinic.order.domain.OrderStatusHistory;
import com.vetclinic.order.domain.RefundStatus;
import com.vetclinic.order.repository.OrderRepository;
import com.vetclinic.order.repository.OrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

// Ghi kết quả hoàn tiền tự động, mỗi hàm là một transaction ngắn có khoá dòng
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    // Số lần lỗi tạm thời tối đa trước khi chuyển cho quản trị viên
    static final int MAX_ATTEMPTS = 5;

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;

    // Lấy đơn đang chờ hoàn tự động
    @Transactional(readOnly = true)
    public Optional<Order> findPending(UUID orderId) {
        return orderRepository.findById(orderId).filter(o -> o.getRefundStatus() == RefundStatus.PENDING);
    }

    // Ghi nhận hoàn tiền thành công
    @Transactional
    public void markAutoRefunded(UUID orderId, String reference) {
        Order order = lockPending(orderId);
        if (order == null) {
            return;
        }
        order.setRefundStatus(RefundStatus.REFUNDED);
        order.setRefundReference(reference);
        order.setRefundedAt(Instant.now());
        note(order, "Đã hoàn tiền tự động qua cổng thanh toán"
                + (reference == null || reference.isBlank() ? "" : " (mã giao dịch hoàn " + reference + ")"));
        log.info("Đơn {} đã hoàn tiền tự động (mã {})", order.getOrderCode(), reference);
    }

    // Không hoàn tự động được, chuyển sang chờ hoàn tay
    @Transactional
    public void markNeedsManual(UUID orderId, RefundStatus status, String reason) {
        Order order = lockPending(orderId);
        if (order == null) {
            return;
        }
        order.setRefundStatus(status);
        order.setRefundNote(truncate(reason));
        note(order, "Không hoàn tiền tự động được, cần quản trị viên hoàn tay: " + reason);
        log.warn("Đơn {}: {} — {}", order.getOrderCode(), status, reason);
    }

    // Đếm lần lỗi tạm thời, quá giới hạn thì chuyển FAILED
    @Transactional
    public void recordAttemptFailure(UUID orderId, String reason) {
        Order order = lockPending(orderId);
        if (order == null) {
            return;
        }
        order.setRefundAttempts(order.getRefundAttempts() + 1);
        order.setRefundNote(truncate(reason));
        if (order.getRefundAttempts() >= MAX_ATTEMPTS) {
            order.setRefundStatus(RefundStatus.FAILED);
            note(order, "Hoàn tiền tự động lỗi " + MAX_ATTEMPTS + " lần, cần quản trị viên hoàn tay: " + reason);
            log.error("Đơn {}: hoàn tiền tự động lỗi {} lần — {}", order.getOrderCode(), MAX_ATTEMPTS, reason);
        }
    }

    private Order lockPending(UUID orderId) {
        return orderRepository.findByIdForUpdate(orderId)
                .filter(o -> o.getRefundStatus() == RefundStatus.PENDING)
                .orElse(null);
    }

    private void note(Order order, String text) {
        historyRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(order.getStatus())
                .toStatus(order.getStatus())
                .changedBy(null)
                .note(truncate(text))
                .build());
    }

    private static String truncate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() > 500 ? text.substring(0, 500) : text;
    }
}
