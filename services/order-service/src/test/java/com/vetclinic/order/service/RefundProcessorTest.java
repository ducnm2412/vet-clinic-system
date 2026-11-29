package com.vetclinic.order.service;

import com.vetclinic.order.domain.Order;
import com.vetclinic.order.domain.OrderStatus;
import com.vetclinic.order.domain.OrderStatusHistory;
import com.vetclinic.order.domain.PaymentMethod;
import com.vetclinic.order.domain.PaymentStatus;
import com.vetclinic.order.domain.RefundStatus;
import com.vetclinic.order.payment.GatewayQueryException;
import com.vetclinic.order.payment.OnlinePaymentGateway;
import com.vetclinic.order.payment.RefundResult;
import com.vetclinic.order.repository.OrderRepository;
import com.vetclinic.order.repository.OrderStatusHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Hoàn tiền tự động: RefundProcessor + RefundService thật, repository và cổng giả. Mọi nhánh không hoàn được
 * phải dẫn tới trạng thái để quản trị viên hoàn tay (MANUAL_REQUIRED / FAILED), không được kẹt ở PENDING mãi.
 */
class RefundProcessorTest {

    private final OrderRepository orderRepository = mock(OrderRepository.class);
    private final OrderStatusHistoryRepository historyRepository = mock(OrderStatusHistoryRepository.class);
    private final OnlinePaymentGateway gateway = mock(OnlinePaymentGateway.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<OnlinePaymentGateway> gatewayProvider = mock(ObjectProvider.class);

    private RefundProcessor processor;
    private Order order;

    @BeforeEach
    void setUp() {
        processor = new RefundProcessor(new RefundService(orderRepository, historyRepository), gatewayProvider);
        order = Order.builder().id(UUID.randomUUID()).orderCode("VC261129-TEST").total(new BigDecimal("503000"))
                .status(OrderStatus.CANCELLED).paymentMethod(PaymentMethod.ONLINE).paymentStatus(PaymentStatus.PAID)
                .refundStatus(RefundStatus.PENDING).build();
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
        when(gatewayProvider.getIfAvailable()).thenReturn(gateway);
    }

    @Test
    void gatewayRefunds_orderBecomesRefunded() {
        when(gateway.refund(any())).thenReturn(Optional.of(new RefundResult(true, "14999999", "OK")));

        processor.process(order.getId());

        assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.REFUNDED);
        assertThat(order.getRefundReference()).isEqualTo("14999999");
        assertThat(order.getRefundedAt()).isNotNull();
        verify(historyRepository).save(any(OrderStatusHistory.class));
    }

    @Test
    void gatewayRejects_goesToFailedForManualRefund() {
        when(gateway.refund(any())).thenReturn(Optional.of(new RefundResult(false, null, "VNPAY từ chối hoàn (mã 02)")));

        processor.process(order.getId());

        assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.FAILED);
        assertThat(order.getRefundNote()).contains("02");
        assertThat(order.getRefundedAt()).isNull();
    }

    @Test
    void gatewayWithoutRefundSupport_goesToManualRequired() {
        when(gateway.refund(any())).thenReturn(Optional.empty());

        processor.process(order.getId());

        assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.MANUAL_REQUIRED);
    }

    @Test
    void noGatewayEnabledOrAutoRefundOff_goesToManualRequiredWithoutCallingAnyGateway() {
        when(gatewayProvider.getIfAvailable()).thenReturn(null);
        processor.process(order.getId());
        assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.MANUAL_REQUIRED);

        order.setRefundStatus(RefundStatus.PENDING);
        when(gatewayProvider.getIfAvailable()).thenReturn(gateway);
        processor.setAutoRefundEnabled(false);
        processor.process(order.getId());
        assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.MANUAL_REQUIRED);
        verify(gateway, never()).refund(any());
    }

    @Test
    void temporaryErrors_areRetriedThenGiveUpAfterMaxAttempts() {
        when(gateway.refund(any())).thenThrow(new GatewayQueryException("VNPAY không trả lời"));

        for (int i = 1; i < RefundService.MAX_ATTEMPTS; i++) {
            processor.process(order.getId());
            assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.PENDING);
            assertThat(order.getRefundAttempts()).isEqualTo(i);
        }
        processor.process(order.getId());

        assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.FAILED);
        assertThat(order.getRefundNote()).contains("không trả lời");
    }

    @Test
    void orderNoLongerPending_isLeftAlone() {
        order.setRefundStatus(RefundStatus.REFUNDED);

        processor.process(order.getId());

        verify(gateway, never()).refund(any());
        assertThat(order.getRefundStatus()).isEqualTo(RefundStatus.REFUNDED);
    }
}
