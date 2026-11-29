package com.vetclinic.order.dto;

import com.vetclinic.order.domain.OrderChannel;
import com.vetclinic.order.domain.OrderStatus;
import com.vetclinic.order.domain.PaymentMethod;
import com.vetclinic.order.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// Bản rút gọn của đơn cho danh sách
public record OrderSummaryResponse(
        UUID id,
        String orderCode,
        OrderStatus status,
        OrderChannel channel,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        Integer totalItems,
        BigDecimal total,
        String recipientName,
        Instant createdAt,
        boolean refundRequired,
        // Nhân viên phụ trách đơn, null nếu chưa có
        UUID assignedStaffId,
        String assignedStaffName
) {
}
