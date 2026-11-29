package com.vetclinic.order.service;

import com.vetclinic.order.domain.Order;
import com.vetclinic.order.domain.OrderStatus;
import com.vetclinic.order.domain.OrderStatusHistory;
import com.vetclinic.order.domain.PaymentMethod;
import com.vetclinic.order.domain.PaymentStatus;
import com.vetclinic.order.dto.MockPaymentSubmitRequest;
import com.vetclinic.order.dto.PaymentInitResponse;
import com.vetclinic.order.dto.PaymentResultResponse;
import com.vetclinic.order.dto.PaymentResultResponse.Outcome;
import com.vetclinic.order.exception.InvalidOrderStateException;
import com.vetclinic.order.exception.ResourceNotFoundException;
import com.vetclinic.order.messaging.OrderPlacedEvents;
import com.vetclinic.order.payment.GatewayResult;
import com.vetclinic.order.payment.GatewayUnavailableException;
import com.vetclinic.order.payment.MockPaymentGateway;
import com.vetclinic.order.payment.OnlinePaymentGateway;
import com.vetclinic.order.payment.QrTransferGateway;
import com.vetclinic.order.repository.OrderRepository;
import com.vetclinic.order.repository.OrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

// Cấp link thanh toán online và ghi nhận kết quả cổng báo về
@Slf4j
@Service
@RequiredArgsConstructor
public class OnlinePaymentService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final ObjectProvider<OnlinePaymentGateway> gatewayProvider;
    private final ObjectProvider<MockPaymentGateway> mockGatewayProvider;
    private final ApplicationEventPublisher eventPublisher;
    private final StaffAssigner staffAssigner;

    // Cấp link trả tiền mới cho đơn của khách, link cũ hết hiệu lực
    @Transactional
    public PaymentInitResponse startPayment(UUID userId, UUID orderId, String clientIp) {
        OnlinePaymentGateway gateway = requireGateway();

        Order order = orderRepository.findById(orderId)
                .filter(o -> userId.equals(o.getUserId()))
                // Trả 404 để người lạ không dò được id đơn
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (order.getPaymentMethod() != PaymentMethod.ONLINE) {
            throw new InvalidOrderStateException("Đơn này không thanh toán online");
        }
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            throw new InvalidOrderStateException("Đơn này đã được thanh toán");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new InvalidOrderStateException("Đơn đã " + (order.getStatus() == OrderStatus.CANCELLED
                    ? "bị huỷ" : "được xử lý") + ", không thể thanh toán");
        }
        if (isExpired(order)) {
            throw new InvalidOrderStateException("Đơn đã quá hạn thanh toán");
        }

        String txnRef = issueTxnRef(order);

        return new PaymentInitResponse(order.getId(), gateway.buildPaymentUrl(order, txnRef, clientIp),
                order.getPaymentExpiresAt());
    }

    // Nhân viên xác nhận đã nhận tiền chuyển khoản QR, chỉ dùng khi cổng QR đang bật
    @Transactional
    public PaymentResultResponse confirmTransferReceived(UUID staffId, UUID orderId) {
        if (!(gatewayProvider.getIfAvailable() instanceof QrTransferGateway)) {
            throw new InvalidOrderStateException(
                    "Cổng chuyển khoản QR chưa được bật, đơn online này không xác nhận tay được");
        }

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (order.getPaymentMethod() != PaymentMethod.ONLINE) {
            throw new InvalidOrderStateException("Đơn này không thanh toán online");
        }
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            return respond(Outcome.ALREADY_PAID, order);
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new InvalidOrderStateException("Đơn đã " + (order.getStatus() == OrderStatus.CANCELLED
                    ? "bị huỷ" : "được xử lý") + ", không ghi nhận thanh toán được");
        }

        // Đơn chưa có mã giao dịch thì cấp mới
        String txnRef = order.getGatewayTxnRef() != null ? order.getGatewayTxnRef() : issueTxnRef(order);
        PaymentResultResponse result = recordGatewayResult(new GatewayResult(
                txnRef, order.getTotal().setScale(0, RoundingMode.HALF_UP), true, "QR-" + order.getOrderCode()));

        if (result.outcome() == Outcome.PAID) {
            // Ghi lại nhân viên đã xác nhận để đối soát
            historyRepository.save(OrderStatusHistory.builder()
                    .order(order)
                    .fromStatus(order.getStatus())
                    .toStatus(order.getStatus())
                    .changedBy(staffId)
                    .note("Nhân viên xác nhận đã nhận tiền chuyển khoản QR")
                    .build());
        }
        return result;
    }

    // Cấp và lưu mã giao dịch mới cho đơn
    private String issueTxnRef(Order order) {
        // Mã giao dịch chỉ gồm chữ và số theo yêu cầu của VNPAY
        String txnRef = order.getOrderCode().replace("-", "")
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        order.setGatewayTxnRef(txnRef);
        // Cắt thời gian về giây cho khớp với cổng
        order.setGatewayTxnCreatedAt(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        orderRepository.save(order);
        return txnRef;
    }

    // Ghi nhận kết quả cổng báo về, gọi lặp lại không gây thêm tác dụng
    @Transactional
    public PaymentResultResponse handleCallback(Map<String, String> params) {
        return recordGatewayResult(requireGateway().verifyCallback(params));
    }

    // Ghi nhận kết quả thanh toán đã được tin cậy
    @Transactional
    public PaymentResultResponse recordGatewayResult(GatewayResult result) {
        Order order = orderRepository.findByGatewayTxnRefForUpdate(result.txnRef()).orElse(null);
        if (order == null) {
            log.warn("Cổng báo giao dịch {} nhưng không có đơn nào mang mã này", result.txnRef());
            return new PaymentResultResponse(Outcome.UNKNOWN_TRANSACTION, null, null, null);
        }

        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            return respond(Outcome.ALREADY_PAID, order);
        }

        if (!result.success()) {
            // Đơn vẫn chờ thanh toán, khách có thể trả lại
            if (order.getStatus() == OrderStatus.PENDING) {
                recordNote(order, "Thanh toán online không thành công, đơn vẫn chờ thanh toán");
            }
            return respond(Outcome.FAILED, order);
        }

        if (order.getTotal().setScale(0, RoundingMode.HALF_UP).compareTo(result.amount()) != 0) {
            log.error("Đơn {}: cổng báo trả {} nhưng tổng đơn là {} — không ghi nhận, cần kiểm tra giao dịch {}",
                    order.getOrderCode(), result.amount(), order.getTotal(), result.txnRef());
            return respond(Outcome.AMOUNT_MISMATCH, order);
        }

        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaidAt(Instant.now());
        order.setGatewayTransactionNo(result.gatewayTransactionNo());
        if (order.getStatus() == OrderStatus.CANCELLED) {
            order.setRefundStatus(OrderService.initialRefundStatus(order));
        }
        orderRepository.save(order);

        if (order.getStatus() == OrderStatus.CANCELLED) {
            // Đơn đã huỷ mà tiền vẫn về thì đánh dấu cần hoàn tiền
            log.warn("Đơn {} đã huỷ nhưng cổng báo đã trả (giao dịch {}) — cần hoàn tiền",
                    order.getOrderCode(), result.gatewayTransactionNo());
            recordNote(order, "Nhận được tiền sau khi đơn đã bị huỷ, cần hoàn tiền cho khách (giao dịch "
                    + result.gatewayTransactionNo() + ")");
        } else {
            log.info("Đơn {} đã thanh toán online (giao dịch {})", order.getOrderCode(),
                    result.gatewayTransactionNo());
            recordNote(order, "Khách đã thanh toán online (giao dịch " + result.gatewayTransactionNo() + ")");
            // Tiền đã về thì chia đơn cho nhân viên và báo có đơn mới
            staffAssigner.assign(order);
            eventPublisher.publishEvent(OrderPlacedEvents.of(order));
        }
        return respond(Outcome.PAID, order);
    }

    // Xử lý lựa chọn từ trang cổng giả lập như một callback có ký
    @Transactional
    public PaymentResultResponse submitMockPayment(UUID userId, MockPaymentSubmitRequest request) {
        MockPaymentGateway mock = mockGatewayProvider.getIfAvailable();
        if (mock == null) {
            throw new GatewayUnavailableException();
        }

        mock.verifyPaymentRequest(request.txnRef(), request.orderCode(), request.amount(), request.signature());

        Order order = orderRepository.findByGatewayTxnRef(request.txnRef())
                .filter(o -> userId.equals(o.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán"));
        log.debug("Cổng giả lập xử lý giao dịch của đơn {}", order.getOrderCode());

        return handleCallback(mock.buildCallback(request.txnRef(), request.amount(), request.outcome()));
    }

    private OnlinePaymentGateway requireGateway() {
        OnlinePaymentGateway gateway = gatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new GatewayUnavailableException();
        }
        return gateway;
    }

    private static boolean isExpired(Order order) {
        return order.getPaymentExpiresAt() != null && Instant.now().isAfter(order.getPaymentExpiresAt());
    }

    // Ghi một dòng lịch sử đơn mà không đổi trạng thái
    private void recordNote(Order order, String note) {
        historyRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(order.getStatus())
                .toStatus(order.getStatus())
                .changedBy(null)
                .note(note)
                .build());
    }

    private static PaymentResultResponse respond(Outcome outcome, Order order) {
        return new PaymentResultResponse(outcome, order.getId(), order.getOrderCode(), order.getPaymentStatus());
    }
}
