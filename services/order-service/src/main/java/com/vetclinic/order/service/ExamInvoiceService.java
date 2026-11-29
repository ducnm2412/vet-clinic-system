package com.vetclinic.order.service;

import com.vetclinic.order.domain.OrderChannel;
import com.vetclinic.order.domain.OrderStatus;
import com.vetclinic.order.domain.PaymentStatus;
import com.vetclinic.order.dto.OrderResponse;
import com.vetclinic.order.messaging.PaymentAmountSetEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.UUID;

// Lập hoá đơn chờ cho khoản khám, không dùng transaction chung để đọc lại được khi tạo trùng
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamInvoiceService {

    private final OrderService orderService;
    private final CustomerInfoLookup customerInfoLookup;

    // Xử lý sự kiện khoản khám có số tiền, dữ liệu sai thì ghi log và bỏ qua
    public void createFromAmountSet(PaymentAmountSetEvent event) {
        if (event == null || event.paymentId() == null || event.customerUserId() == null
                || event.amount() == null || event.amount().signum() <= 0) {
            log.warn("Bỏ qua sự kiện payment.amount-set thiếu dữ liệu: {}", event);
            return;
        }

        try {
            orderService.createExamInvoiceIfAbsent(event.paymentId(), event.customerUserId(), event.amount());
        } catch (DataIntegrityViolationException e) {
            // Hoá đơn đã có từ trước thì bỏ qua
            log.info("Khoản khám {} đã có hoá đơn, bỏ qua sự kiện", event.paymentId());
        }
    }

    // Mở hoá đơn của khoản khám, chưa có thì lập bù và điền thông tin khách
    public OrderResponse getOrCreate(UUID examPaymentId, String bearerToken) {
        OrderResponse invoice;
        try {
            invoice = orderService.getOrCreateExamInvoice(examPaymentId, bearerToken);
        } catch (DataIntegrityViolationException e) {
            // Bị tạo trùng cùng lúc thì đọc lại hoá đơn đã có
            invoice = orderService.getOrCreateExamInvoice(examPaymentId, bearerToken);
        }
        return withCustomerInfo(invoice, bearerToken);
    }

    private OrderResponse withCustomerInfo(OrderResponse invoice, String bearerToken) {
        boolean waiting = invoice.channel() == OrderChannel.COUNTER
                && invoice.status() == OrderStatus.PENDING
                && invoice.paymentStatus() == PaymentStatus.UNPAID;
        boolean missingName = OrderService.DEFAULT_CUSTOMER_NAME.equals(invoice.recipientName());
        boolean missingPhone = invoice.recipientPhone() == null || invoice.recipientPhone().isBlank();
        if (!waiting || invoice.userId() == null || !(missingName || missingPhone)) {
            return invoice;
        }

        try {
            CustomerInfoLookup.CustomerInfo info = customerInfoLookup.find(invoice.userId(), bearerToken);
            return info.isEmpty() ? invoice : orderService.applyCustomerInfo(invoice.id(), info.name(), info.phone());
        } catch (RuntimeException e) {
            // Lỗi điền thông tin khách không được chặn việc mở hoá đơn
            log.warn("Không điền được thông tin khách cho hoá đơn {}", invoice.id(), e);
            return invoice;
        }
    }
}
