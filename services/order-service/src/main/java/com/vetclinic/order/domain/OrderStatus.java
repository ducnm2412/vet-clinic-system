package com.vetclinic.order.domain;

import java.util.Set;

// Các trạng thái của đơn hàng
public enum OrderStatus {

    // Vừa đặt, chờ nhân viên xác nhận, chưa trừ kho
    PENDING,

    // Nhân viên đã xác nhận và đã trừ kho
    CONFIRMED,

    // Đang giao hàng
    SHIPPING,

    // Đã giao và thu tiền xong
    COMPLETED,

    // Đã huỷ, nếu đã trừ kho thì phải hoàn kho
    CANCELLED;

    // Các trạng thái được phép chuyển tới từ trạng thái hiện tại
    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case PENDING -> Set.of(CONFIRMED, CANCELLED);
            case CONFIRMED -> Set.of(SHIPPING, CANCELLED);
            case SHIPPING -> Set.of(COMPLETED);
            // Trạng thái kết thúc, không chuyển tiếp được
            case COMPLETED, CANCELLED -> Set.of();
        };
    }

    public boolean canTransitionTo(OrderStatus target) {
        return allowedNext().contains(target);
    }

    // Từ CONFIRMED trở đi kho đã bị trừ
    public boolean stockAlreadyDeducted() {
        return this == CONFIRMED || this == SHIPPING || this == COMPLETED;
    }
}
