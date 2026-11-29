package com.vetclinic.order.service;

import com.vetclinic.order.domain.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// Kiểm tra luật chuyển trạng thái đơn
class OrderStatusTest {

    @Test
    void pending_canGoToConfirmedOrCancelled() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.CONFIRMED)).isTrue();
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
    }

    @Test
    void pending_cannotSkipToShippingOrCompleted() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.SHIPPING)).isFalse();
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.COMPLETED)).isFalse();
    }

    @Test
    void confirmed_canShipOrCancel() {
        assertThat(OrderStatus.CONFIRMED.canTransitionTo(OrderStatus.SHIPPING)).isTrue();
        assertThat(OrderStatus.CONFIRMED.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
    }

    @Test
    void shipping_canOnlyComplete() {
        assertThat(OrderStatus.SHIPPING.canTransitionTo(OrderStatus.COMPLETED)).isTrue();
        // Đơn đang giao không huỷ được
        assertThat(OrderStatus.SHIPPING.canTransitionTo(OrderStatus.CANCELLED)).isFalse();
    }

    @Test
    void terminalStates_haveNoNextStep() {
        assertThat(OrderStatus.COMPLETED.allowedNext()).isEmpty();
        assertThat(OrderStatus.CANCELLED.allowedNext()).isEmpty();
    }

    @Test
    void stockDeducted_onlyFromConfirmedOnward() {
        // Kho chỉ bị trừ từ lúc xác nhận
        assertThat(OrderStatus.PENDING.stockAlreadyDeducted()).isFalse();
        assertThat(OrderStatus.CONFIRMED.stockAlreadyDeducted()).isTrue();
        assertThat(OrderStatus.SHIPPING.stockAlreadyDeducted()).isTrue();
        assertThat(OrderStatus.COMPLETED.stockAlreadyDeducted()).isTrue();
        assertThat(OrderStatus.CANCELLED.stockAlreadyDeducted()).isFalse();
    }
}
