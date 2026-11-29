package com.vetclinic.payment.service;

import com.vetclinic.payment.domain.Payment;
import com.vetclinic.payment.domain.PaymentItem;
import com.vetclinic.payment.domain.PaymentMethod;
import com.vetclinic.payment.domain.PaymentStatus;
import com.vetclinic.payment.dto.PaymentItemResponse;
import com.vetclinic.payment.dto.PaymentResponse;
import com.vetclinic.payment.dto.SetItemsRequest;
import com.vetclinic.payment.exception.InvalidPaymentRequestException;
import com.vetclinic.payment.exception.InvalidPaymentStateException;
import com.vetclinic.payment.exception.ResourceNotFoundException;
import com.vetclinic.payment.messaging.PaymentAmountSetEvent;
import com.vetclinic.payment.messaging.PaymentCompletedEvent;
import com.vetclinic.payment.messaging.PrescriptionDispensedEvent;
import com.vetclinic.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ApplicationEventPublisher applicationEventPublisher;

    // Danh sách khoản chờ nhập tiền hoặc chờ thu tiền
    @Transactional(readOnly = true)
    public List<PaymentResponse> listPending() {
        return paymentRepository
                .findByStatusInOrderByCreatedAtAsc(List.of(PaymentStatus.PENDING_AMOUNT, PaymentStatus.PENDING_PAYMENT))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Nhập thẳng tổng tiền, chỉ khi khoản đang chờ nhập tiền
    @Transactional
    public PaymentResponse setAmount(UUID id, BigDecimal amount) {
        Payment payment = getAwaitingAmountOrThrow(id);
        return confirmAmount(payment, amount);
    }

    // Chốt tiền theo từng dòng thuốc, phải gửi đủ mọi dòng của phiếu
    @Transactional
    public PaymentResponse setItems(UUID id, SetItemsRequest request) {
        Payment payment = getAwaitingAmountOrThrow(id);
        List<SetItemsRequest.Line> lines = request.items();

        Map<UUID, PaymentItem> byId = new HashMap<>();
        payment.getItems().forEach(item -> byId.put(item.getId(), item));

        Set<UUID> seen = new HashSet<>();
        for (SetItemsRequest.Line line : lines) {
            if (!byId.containsKey(line.itemId())) {
                throw new InvalidPaymentRequestException("Dòng thuốc " + line.itemId() + " không thuộc phiếu này");
            }
            if (!seen.add(line.itemId())) {
                throw new InvalidPaymentRequestException("Dòng thuốc " + line.itemId() + " bị gửi hai lần");
            }
        }
        if (seen.size() != byId.size()) {
            throw new InvalidPaymentRequestException(
                    "Phiếu có " + byId.size() + " dòng thuốc nhưng chỉ nhận được " + seen.size() + " dòng");
        }

        if (request.serviceAmount() != null) {
            payment.setServiceAmount(request.serviceAmount());
        }
        if (request.serviceName() != null && !request.serviceName().isBlank()) {
            payment.setServiceName(request.serviceName().strip());
        }

        // Tổng bằng tiền dịch vụ cộng tiền các dòng thuốc
        BigDecimal total = payment.getServiceAmount() == null ? BigDecimal.ZERO : payment.getServiceAmount();
        for (SetItemsRequest.Line line : lines) {
            PaymentItem item = byId.get(line.itemId());
            BigDecimal lineAmount = line.unitPrice().multiply(BigDecimal.valueOf(line.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            item.setUnitPrice(line.unitPrice());
            item.setQuantity(line.quantity());
            item.setLineAmount(lineAmount);
            total = total.add(lineAmount);
        }
        if (total.signum() <= 0) {
            throw new InvalidPaymentRequestException("Tổng tiền phải lớn hơn 0");
        }
        return confirmAmount(payment, total);
    }

    private Payment getAwaitingAmountOrThrow(UUID id) {
        Payment payment = getOrThrow(id);
        if (payment.getStatus() != PaymentStatus.PENDING_AMOUNT) {
            throw new InvalidPaymentStateException(
                    "Payment " + id + " is not awaiting amount (status=" + payment.getStatus() + ")");
        }
        return payment;
    }

    private PaymentResponse confirmAmount(Payment payment, BigDecimal amount) {
        payment.setAmount(amount);
        payment.setStatus(PaymentStatus.PENDING_PAYMENT);
        paymentRepository.saveAndFlush(payment);

        // Báo order-service dựng hoá đơn chờ thanh toán
        applicationEventPublisher.publishEvent(
                new PaymentAmountSetEvent(payment.getId(), payment.getCustomerUserId(), amount));
        return toResponse(payment);
    }

    // Xác nhận đã thu tiền mặt, gọi lại khi đã hoàn tất thì không lỗi
    @Transactional
    public PaymentResponse confirmCash(UUID id) {
        Payment payment = getOrThrow(id);

        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            return toResponse(payment);
        }

        if (payment.getStatus() != PaymentStatus.PENDING_PAYMENT) {
            throw new InvalidPaymentStateException(
                    "Payment " + id + " is not awaiting payment (status=" + payment.getStatus() + ")");
        }

        complete(payment, PaymentMethod.CASH);
        return toResponse(payment);
    }

    // Hoàn tất khoản khám khi hoá đơn tại quầy đã thu, dữ liệu lạ chỉ ghi log không ném lỗi
    @Transactional
    public void completeFromInvoice(UUID paymentId, String method, UUID orderId) {
        PaymentMethod paymentMethod;
        try {
            paymentMethod = PaymentMethod.valueOf(method);
        } catch (IllegalArgumentException | NullPointerException e) {
            log.error("Invoice {} paid with unknown method '{}', payment {} left untouched", orderId, method, paymentId);
            return;
        }

        Payment payment = paymentRepository.findById(paymentId).orElse(null);
        if (payment == null) {
            log.error("Invoice {} references unknown payment {}, ignored", orderId, paymentId);
            return;
        }

        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            log.info("Payment {} already COMPLETED, invoice {} event ignored", paymentId, orderId);
            return;
        }

        if (payment.getStatus() != PaymentStatus.PENDING_PAYMENT) {
            log.error("Invoice {} paid but payment {} is {} (expected PENDING_PAYMENT), left untouched",
                    orderId, paymentId, payment.getStatus());
            return;
        }

        complete(payment, paymentMethod);
        log.info("Payment {} completed as {} via invoice {}", paymentId, paymentMethod, orderId);
    }

    // Chuyển khoản thu sang trạng thái đã thanh toán
    private void complete(Payment payment, PaymentMethod method) {
        payment.setMethod(method);
        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setPaidAt(Instant.now());
        paymentRepository.saveAndFlush(payment);

        // Phát sự kiện thanh toán xong, gửi đi sau khi commit
        applicationEventPublisher.publishEvent(
                new PaymentCompletedEvent(payment.getId(), payment.getMedicalRecordId(), payment.getAppointmentId()));

        // Gửi các dòng thuốc đã phát để trừ kho, bỏ dòng chưa có số lượng
        List<PrescriptionDispensedEvent.Line> dispensed = payment.getItems().stream()
                .filter(item -> item.getQuantity() != null && item.getQuantity() > 0)
                .map(item -> new PrescriptionDispensedEvent.Line(item.getMedicationName(), item.getQuantity()))
                .toList();
        if (!dispensed.isEmpty()) {
            applicationEventPublisher.publishEvent(new PrescriptionDispensedEvent(payment.getId(), dispensed));
        }

        log.info("Payment {} confirmed as {}", payment.getId(), method);
    }

    // Lấy một khoản thu theo id
    @Transactional(readOnly = true)
    public PaymentResponse get(UUID id) {
        return toResponse(getOrThrow(id));
    }

    private Payment getOrThrow(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + id));
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getMedicalRecordId(), payment.getAppointmentId(),
                payment.getCustomerUserId(), payment.getAmount(), payment.getServiceName(), payment.getServiceAmount(),
                payment.getMethod(), payment.getStatus(),
                payment.getPaidAt(), payment.getItems().stream().map(this::toItemResponse).toList(),
                payment.getCreatedAt(), payment.getUpdatedAt());
    }

    private PaymentItemResponse toItemResponse(PaymentItem item) {
        return new PaymentItemResponse(item.getId(), item.getMedicationName(), item.getDosage(), item.getFrequency(),
                item.getDurationDays(), item.getUnitPrice(), item.getQuantity(), item.getLineAmount());
    }
}
