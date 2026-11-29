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

/**
 * Ghi kết quả hoàn tiền tự động của một đơn. Mỗi hàm là một transaction ngắn có khoá dòng; lời gọi cổng
 * nằm NGOÀI các transaction này (ở {@link RefundProcessor}) để không giữ khoá khi chờ mạng.
 * Mọi hàm chỉ đổi đơn đang PENDING: quản trị viên đã xử lý tay trong lúc chờ cổng thì giữ nguyên.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    /** Gọi cổng lỗi tạm thời liên tiếp chừng này lần thì thôi tự động, chuyển cho quản trị viên. */
    static final int MAX_ATTEMPTS = 5;

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;

    /** Đơn còn đang chờ hoàn tự động — đọc để gọi cổng. */
    @Transactional(readOnly = true)
    public Optional<Order> findPending(UUID orderId) {
        return orderRepository.findById(orderId).filter(o -> o.getRefundStatus() == RefundStatus.PENDING);
    }

    /** Cổng hoàn thành công. */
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

    /** Không hoàn tự động được (cổng không hỗ trợ, từ chối hẳn, hoặc tính năng đang tắt): chờ hoàn tay. */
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

    /** Gọi cổng lỗi tạm thời: đếm lần thử, quá MAX_ATTEMPTS thì chuyển FAILED cho quản trị viên. */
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
