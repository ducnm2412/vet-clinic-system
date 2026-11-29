package com.vetclinic.order.dto;

import com.vetclinic.order.domain.OrderChannel;
import com.vetclinic.order.domain.OrderStatus;
import com.vetclinic.order.domain.PaymentMethod;
import com.vetclinic.order.domain.PaymentStatus;
import com.vetclinic.order.domain.RefundStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String orderCode,
        UUID userId,
        OrderStatus status,
        OrderChannel channel,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        String recipientName,
        String recipientPhone,
        String shippingAddress,
        String note,
        BigDecimal subtotal,
        BigDecimal shippingFee,
        UUID examPaymentId,
        BigDecimal examAmount,
        BigDecimal total,
        List<OrderItemResponse> items,
        Instant createdAt,
        Instant confirmedAt,
        Instant completedAt,
        Instant paidAt,
        Instant paymentExpiresAt,
        String transferReference,
        Instant cancelledAt,
        String cancelReason,
        // Đơn online đã trả tiền nhưng bị huỷ: nhân viên cần hoàn tiền thủ công cho khách.
        boolean refundRequired,
        // Tiến trình hoàn tiền (PENDING tự động / REFUNDED / FAILED / MANUAL_REQUIRED); null nếu không cần hoàn.
        RefundStatus refundStatus,
        // Đã hoàn tiền thủ công: lúc ghi nhận và ghi chú (mã giao dịch hoàn…); null nếu chưa.
        Instant refundedAt,
        String refundNote,
        // Nhân viên phụ trách đơn (được chia hoặc tự nhận); null nếu chưa ai.
        UUID assignedStaffId,
        String assignedStaffName
) {
}
