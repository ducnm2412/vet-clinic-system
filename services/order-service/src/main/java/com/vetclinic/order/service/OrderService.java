package com.vetclinic.order.service;

import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vetclinic.order.client.PaymentClient;
import com.vetclinic.order.client.ProductClient;
import com.vetclinic.order.domain.Cart;
import com.vetclinic.order.domain.CartItem;
import com.vetclinic.order.domain.Order;
import com.vetclinic.order.domain.OrderChannel;
import com.vetclinic.order.domain.OrderItem;
import com.vetclinic.order.domain.OrderStatus;
import com.vetclinic.order.domain.OrderStatusHistory;
import com.vetclinic.order.domain.PaymentMethod;
import com.vetclinic.order.domain.PaymentStatus;
import com.vetclinic.order.domain.RefundStatus;
import com.vetclinic.order.dto.CheckoutRequest;
import com.vetclinic.order.dto.CollectCounterInvoiceRequest;
import com.vetclinic.order.dto.CounterInvoiceRequest;
import com.vetclinic.order.dto.OrderItemResponse;
import com.vetclinic.order.dto.OrderResponse;
import com.vetclinic.order.dto.OrderStatusHistoryResponse;
import com.vetclinic.order.dto.OrderSummaryResponse;
import com.vetclinic.order.dto.PageResponse;
import com.vetclinic.order.exception.EmptyCartException;
import com.vetclinic.order.exception.InvalidOrderStateException;
import com.vetclinic.order.exception.PaymentServiceUnavailableException;
import com.vetclinic.order.exception.ProductUnavailableException;
import com.vetclinic.order.exception.ResourceNotFoundException;
import com.vetclinic.order.exception.StockServiceUnavailableException;
import com.vetclinic.order.messaging.InvoicePaidEvent;
import com.vetclinic.order.messaging.OrderCancelledEvent;
import com.vetclinic.order.messaging.OrderCompletedEvent;
import com.vetclinic.order.messaging.OrderPlacedEvents;
import com.vetclinic.order.messaging.OrderStatusChangedEvent;
import com.vetclinic.order.payment.GatewayUnavailableException;
import com.vetclinic.order.payment.OnlinePaymentGateway;
import com.vetclinic.order.repository.CartRepository;
import com.vetclinic.order.repository.OrderRepository;
import com.vetclinic.order.repository.OrderStatusHistoryRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** CN-33, CN-35, CN-36, CN-37: đặt hàng và xử lý đơn. */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final DateTimeFormatter CODE_DATE = DateTimeFormatter.ofPattern("yyMMdd");

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final CartRepository cartRepository;
    private final CartService cartService;
    private final ProductClient productClient;
    private final PaymentClient paymentClient;
    /** Chỉ dùng để đọc câu giải thích trong thân lỗi 409 của product-service. */
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    /** Rỗng khi hệ thống chưa bật cổng thanh toán online nào. */
    private final ObjectProvider<OnlinePaymentGateway> onlineGateway;
    private final StaffAssigner staffAssigner;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${order.shipping-fee}")
    private BigDecimal shippingFee;

    // Đơn ONLINE phải trả trong khoảng này kể từ lúc đặt, quá hạn thì bị tự huỷ.
    @Value("${order.online-payment-timeout-minutes}")
    private long onlinePaymentTimeoutMinutes;

    // ---------- CN-33: đặt hàng ----------

    public OrderResponse checkout(UUID userId, CheckoutRequest request) {
        return checkout(userId, null, request);
    }

    @Transactional
    public OrderResponse checkout(UUID userId, String customerEmail, CheckoutRequest request) {
        // Không cho đặt đơn online khi chưa có cổng để trả: đơn sẽ kẹt chờ thanh toán rồi tự huỷ.
        if (request.paymentMethod() == PaymentMethod.ONLINE && onlineGateway.getIfAvailable() == null) {
            throw new GatewayUnavailableException();
        }

        Cart cart = cartService.getOrCreateCart(userId);
        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException();
        }

        Order order = Order.builder()
                .orderCode(generateOrderCode())
                .userId(userId)
                .customerEmail(customerEmail)
                .status(OrderStatus.PENDING)
                .paymentMethod(request.paymentMethod())
                .recipientName(request.recipientName())
                .recipientPhone(request.recipientPhone())
                .shippingAddress(request.shippingAddress())
                .note(request.note())
                .shippingFee(shippingFee)
                .build();
        if (request.paymentMethod() == PaymentMethod.ONLINE) {
            // Đơn ONLINE ở PENDING/UNPAID cho tới khi cổng báo đã trả; hết hạn mà chưa trả thì tự huỷ.
            order.setPaymentExpiresAt(Instant.now().plus(Duration.ofMinutes(onlinePaymentTimeoutMinutes)));
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();

        for (CartItem cartItem : cart.getItems()) {
            // Giá và tồn kho lấy từ product-service tại đúng thời điểm này, không tin
            // bất cứ con số nào client gửi lên.
            ProductClient.ProductView p = cartService.fetchProduct(cartItem.getProductId());

            if (Boolean.FALSE.equals(p.active())) {
                throw new ProductUnavailableException("Sản phẩm đã ngừng bán: " + p.name());
            }
            if (p.stockQuantity() < cartItem.getQuantity()) {
                throw new ProductUnavailableException(
                        "Sản phẩm \"" + p.name() + "\" chỉ còn " + p.stockQuantity() + " " + p.unit()
                                + ", không đủ " + cartItem.getQuantity());
            }

            BigDecimal lineTotal = p.price().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            subtotal = subtotal.add(lineTotal);

            items.add(OrderItem.builder()
                    .order(order)
                    .productId(p.id())
                    .sku(p.sku())
                    .productName(p.name())
                    .unitPrice(p.price())
                    .quantity(cartItem.getQuantity())
                    .lineTotal(lineTotal)
                    .build());
        }

        order.setItems(items);
        order.setSubtotal(subtotal);
        order.setTotal(subtotal.add(shippingFee));

        orderRepository.saveAndFlush(order);
        recordHistory(order, null, OrderStatus.PENDING, userId, "Khách đặt hàng");

        // Đơn đã tạo xong thì giỏ phải rỗng, tránh khách bấm đặt hai lần.
        cart.getItems().clear();
        cartRepository.save(cart);

        log.info("Đã tạo đơn {} cho user {} — {} dòng hàng, tổng {}",
                order.getOrderCode(), userId, items.size(), order.getTotal());

        // Đơn online chưa trả thì nhân viên chưa xác nhận được: báo khi tiền về (OnlinePaymentService).
        if (order.getPaymentMethod() != PaymentMethod.ONLINE) {
            staffAssigner.assign(order);
            eventPublisher.publishEvent(OrderPlacedEvents.of(order));
        }

        return toResponse(order);
    }

    // ---------- Hoá đơn gộp tại quầy ----------

    /**
     * Nhân viên lập và thu hoá đơn tại quầy trong một lần: tiền khám/thuốc (nếu có) cộng các sản
     * phẩm khách mua, thu bằng tiền mặt hoặc chuyển khoản. Dùng cho khách lẻ không khám, hoặc thay
     * hoá đơn chờ còn trống của cùng khoản khám. Hoá đơn ra đời là COMPLETED và PAID.
     *
     * Mọi con số lấy từ server: giá và tồn kho từ product-service, số tiền khám và chủ khoản khám từ
     * payment-service. Request chỉ chọn "khoản nào, sản phẩm nào, bao nhiêu".
     *
     * Trừ kho đặt SAU CÙNG (sau khi đơn đã flush xuống DB): trừ kho là bước duy nhất không rollback
     * được, nên mọi lỗi dữ liệu phải lộ ra trước nó. Còn lại một khe rất hẹp là commit hỏng sau khi
     * product-service đã trừ, giống rủi ro đã chấp nhận ở confirm().
     */
    @Transactional
    public OrderResponse createCounterInvoice(UUID staffId, CounterInvoiceRequest request, String bearerToken) {
        PaymentClient.PaymentView payment = request.examPaymentId() == null
                ? null
                : loadPayableExam(request.examPaymentId(), bearerToken);

        BigDecimal examAmount = payment == null ? BigDecimal.ZERO : payment.amount();
        UUID customerUserId = payment == null ? null : payment.customerUserId();

        Instant now = Instant.now();
        Order order = Order.builder()
                .orderCode(generateOrderCode())
                .userId(customerUserId)
                .status(OrderStatus.COMPLETED)
                .channel(OrderChannel.COUNTER)
                .paymentMethod(request.paymentMethod())
                .paymentStatus(PaymentStatus.PAID)
                .recipientName(counterCustomerName(request.customerName(), customerUserId))
                .recipientPhone(request.customerPhone() == null ? "" : request.customerPhone())
                .shippingAddress("Nhận tại quầy")
                .note(request.note())
                .shippingFee(BigDecimal.ZERO)
                .examPaymentId(request.examPaymentId())
                .examAmount(examAmount)
                // Mã giao dịch chỉ có nghĩa với chuyển khoản; tiền mặt thì bỏ.
                .transferReference(request.paymentMethod() == PaymentMethod.BANK_TRANSFER
                        ? blankToNull(request.transferReference()) : null)
                .confirmedAt(now)
                .completedAt(now)
                .paidAt(now)
                .build();

        replaceLines(order, request.items());

        try {
            orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException e) {
            // Hai nhân viên cùng lập hoá đơn cho một khoản khám: ràng buộc UNIQUE chặn người đến sau.
            throw new InvalidOrderStateException("Khoản khám này đã nằm trong một hoá đơn khác");
        }

        recordHistory(order, null, OrderStatus.CONFIRMED, staffId, "Lập hoá đơn tại quầy");
        recordHistory(order, OrderStatus.CONFIRMED, OrderStatus.COMPLETED, staffId,
                "Đã thu tiền: " + request.paymentMethod());
        orderRepository.flush();

        if (!order.getItems().isEmpty()) {
            deductStock(order, bearerToken);
            eventPublisher.publishEvent(new OrderCompletedEvent(order.getId(), order.getItems().stream()
                    .map(i -> new OrderCompletedEvent.Line(i.getProductId(), i.getQuantity()))
                    .toList()));
        }
        if (payment != null) {
            eventPublisher.publishEvent(new InvoicePaidEvent(
                    order.getId(), request.examPaymentId(), request.paymentMethod().name()));
        }

        log.info("Hoá đơn tại quầy {}: {} dòng hàng, tiền khám {}, tổng {}, thu bằng {}",
                order.getOrderCode(), order.getItems().size(), examAmount, order.getTotal(), request.paymentMethod());

        return toResponse(order);
    }

    /** Khoản khám phải có thật, đã có số tiền, đang chờ thu và chưa nằm trong hoá đơn nào. */
    private PaymentClient.PaymentView loadPayableExam(UUID examPaymentId, String bearerToken) {
        Optional<Order> existing = orderRepository.findByExamPaymentId(examPaymentId);
        if (existing.isPresent()) {
            // Hoá đơn chờ thanh toán còn trống (chưa thêm sản phẩm) được thay bằng hoá đơn thu ngay
            // này; mọi trường hợp khác là khoản khám đã nằm trong một hoá đơn thật.
            supersedeEmptyPendingInvoice(existing.get());
        }
        return fetchPayableExam(examPaymentId, bearerToken);
    }

    private PaymentClient.PaymentView fetchPayableExam(UUID examPaymentId, String bearerToken) {
        PaymentClient.PaymentView payment;
        try {
            payment = paymentClient.getPayment(examPaymentId, bearerToken);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Không tìm thấy khoản khám: " + examPaymentId);
        } catch (FeignException e) {
            throw new PaymentServiceUnavailableException(e);
        }

        if (!"PENDING_PAYMENT".equals(payment.status())) {
            throw new InvalidOrderStateException(
                    "Khoản khám không ở trạng thái chờ thu tiền (hiện là " + payment.status() + ")");
        }
        if (payment.amount() == null || payment.amount().signum() <= 0) {
            throw new InvalidOrderStateException("Khoản khám chưa có số tiền cần thu");
        }
        return payment;
    }

    private void supersedeEmptyPendingInvoice(Order candidate) {
        Order invoice = orderRepository.findByIdForUpdate(candidate.getId()).orElse(null);
        if (invoice == null || !isPendingCounterInvoice(invoice) || !invoice.getItems().isEmpty()) {
            throw new InvalidOrderStateException("Khoản khám này đã nằm trong một hoá đơn khác");
        }
        closePendingCounterInvoice(invoice, null, "Thay bằng hoá đơn thu ngay tại quầy", true);
        orderRepository.flush();
    }

    // ---------- Hoá đơn chờ thanh toán của khoản khám ----------

    /**
     * Lập hoá đơn chờ thanh toán (PENDING/UNPAID, kênh COUNTER) cho một khoản khám vừa có số tiền.
     * Chưa có sản phẩm nào: nhân viên mở ra thêm hàng rồi thu tiền sau. Idempotent theo khoản khám —
     * sự kiện giao lại hay nhân viên mở trước khi sự kiện tới đều chỉ cho ra một hoá đơn.
     *
     * Ràng buộc UNIQUE trên exam_payment_id là chốt chặn cuối: khi hai luồng cùng tạo, người đến sau nhận
     * DataIntegrityViolationException (để ExamInvoiceService đọc lại hoá đơn đã có).
     *
     * @return hoá đơn của khoản khám này (mới tạo hoặc đã có từ trước)
     */
    @Transactional
    public Order createExamInvoiceIfAbsent(UUID examPaymentId, UUID customerUserId, BigDecimal amount) {
        Optional<Order> existing = orderRepository.findByExamPaymentId(examPaymentId);
        if (existing.isPresent()) {
            return existing.get();
        }

        Order order = Order.builder()
                .orderCode(generateOrderCode())
                .userId(customerUserId)
                .status(OrderStatus.PENDING)
                .channel(OrderChannel.COUNTER)
                .paymentStatus(PaymentStatus.UNPAID)
                .recipientName(counterCustomerName(null, customerUserId))
                .recipientPhone("")
                .shippingAddress("Nhận tại quầy")
                .subtotal(BigDecimal.ZERO)
                .shippingFee(BigDecimal.ZERO)
                .examPaymentId(examPaymentId)
                .examAmount(amount)
                .total(amount)
                .build();
        orderRepository.saveAndFlush(order);
        recordHistory(order, null, OrderStatus.PENDING, null, "Lập hoá đơn chờ thanh toán cho khoản khám");

        log.info("Đã lập hoá đơn chờ {} cho khoản khám {} — {}", order.getOrderCode(), examPaymentId, amount);
        return order;
    }

    /** Hoá đơn của khoản khám; chưa có (sự kiện bị lỡ, khoản khám cũ) thì lập bù từ số liệu của payment-service. */
    @Transactional
    public OrderResponse getOrCreateExamInvoice(UUID examPaymentId, String bearerToken) {
        Optional<Order> existing = orderRepository.findByExamPaymentId(examPaymentId);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        PaymentClient.PaymentView payment = fetchPayableExam(examPaymentId, bearerToken);
        return toResponse(createExamInvoiceIfAbsent(examPaymentId, payment.customerUserId(), payment.amount()));
    }

    /**
     * Điền tên và số điện thoại của khách vào hoá đơn chờ. Chỉ điền vào chỗ còn trống/tên tạm: thứ nhân
     * viên đã gõ không bị ghi đè, và hoá đơn đã thu hay đã huỷ thì giữ nguyên.
     */
    @Transactional
    public OrderResponse applyCustomerInfo(UUID orderId, String name, String phone) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));
        if (isPendingCounterInvoice(order)) {
            if (blankToNull(name) != null && DEFAULT_CUSTOMER_NAME.equals(order.getRecipientName())) {
                order.setRecipientName(name.strip());
            }
            if (blankToNull(phone) != null && blankToNull(order.getRecipientPhone()) == null) {
                order.setRecipientPhone(phone.strip());
            }
        }
        return toResponse(order);
    }

    private static boolean isPendingCounterInvoice(Order o) {
        return o.getChannel() == OrderChannel.COUNTER
                && o.getStatus() == OrderStatus.PENDING
                && o.getPaymentStatus() == PaymentStatus.UNPAID;
    }

    /**
     * Thay danh sách sản phẩm trên hoá đơn chờ. Chưa trừ kho: kho chỉ bị trừ lúc thu.
     * Khoá dòng để hai nhân viên không ghi đè lẫn nhau.
     */
    @Transactional
    public OrderResponse replaceCounterItems(UUID orderId, List<CounterInvoiceRequest.Line> lines) {
        Order order = requirePendingUnpaidCounter(orderId);
        replaceLines(order, lines);
        return toResponse(order);
    }

    /**
     * Thu tiền hoá đơn chờ: kiểm lại giá và kho, trừ kho, chốt PAID/COMPLETED, phát sự kiện đã có
     * (trừ kho + hoàn tất khoản khám). Giá hoặc kho đã đổi thì trả lỗi để nhân viên nạp lại.
     */
    @Transactional
    public OrderResponse collectCounterInvoice(UUID orderId, UUID staffId,
                                               CollectCounterInvoiceRequest request, String bearerToken) {
        Order order = requirePendingUnpaidCounter(orderId);
        requireCurrentPricesAndStock(order);
        if (order.getExamPaymentId() != null) {
            // Khoản khám có thể đã được thu theo đường khác (confirm-cash) từ lúc hoá đơn được lập.
            // Hỏi lại payment-service để không thu và trừ kho cho một khoản đã xong.
            fetchPayableExam(order.getExamPaymentId(), bearerToken);
        }

        Instant now = Instant.now();
        order.setStatus(OrderStatus.COMPLETED);
        order.setPaymentMethod(request.paymentMethod());
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaidAt(now);
        order.setConfirmedAt(now);
        order.setCompletedAt(now);
        order.setTransferReference(request.paymentMethod() == PaymentMethod.BANK_TRANSFER
                ? blankToNull(request.transferReference()) : null);
        if (blankToNull(request.customerName()) != null) {
            order.setRecipientName(request.customerName().strip());
        }
        if (request.customerPhone() != null) {
            order.setRecipientPhone(request.customerPhone());
        }
        if (request.note() != null) {
            order.setNote(blankToNull(request.note()));
        }

        recordHistory(order, OrderStatus.PENDING, OrderStatus.CONFIRMED, staffId, "Thu tiền tại quầy");
        recordHistory(order, OrderStatus.CONFIRMED, OrderStatus.COMPLETED, staffId,
                "Đã thu tiền: " + request.paymentMethod());
        orderRepository.flush();

        if (!order.getItems().isEmpty()) {
            deductStock(order, bearerToken);
            eventPublisher.publishEvent(new OrderCompletedEvent(order.getId(), order.getItems().stream()
                    .map(i -> new OrderCompletedEvent.Line(i.getProductId(), i.getQuantity()))
                    .toList()));
        }
        if (order.getExamPaymentId() != null) {
            eventPublisher.publishEvent(new InvoicePaidEvent(
                    order.getId(), order.getExamPaymentId(), request.paymentMethod().name()));
        }

        log.info("Đã thu hoá đơn quầy {}: {} dòng hàng, tiền khám {}, tổng {}, thu bằng {}",
                order.getOrderCode(), order.getItems().size(), order.getExamAmount(), order.getTotal(),
                request.paymentMethod());
        return toResponse(order);
    }

    private Order requirePendingUnpaidCounter(UUID orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));
        if (!isPendingCounterInvoice(order)) {
            throw new InvalidOrderStateException(
                    "Chỉ sửa hoặc thu được hoá đơn tại quầy đang chờ thanh toán");
        }
        return order;
    }

    /** Chụp giá hiện tại từ product-service vào hoá đơn. Chưa trừ kho. */
    private void replaceLines(Order order, List<CounterInvoiceRequest.Line> lines) {
        List<OrderItem> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<UUID, Integer> line : mergeLines(lines).entrySet()) {
            ProductClient.ProductView p = cartService.fetchProduct(line.getKey());
            int quantity = line.getValue();
            requireSellable(p, quantity);

            BigDecimal lineTotal = p.price().multiply(BigDecimal.valueOf(quantity));
            subtotal = subtotal.add(lineTotal);
            items.add(OrderItem.builder()
                    .order(order)
                    .productId(p.id())
                    .sku(p.sku())
                    .productName(p.name())
                    .unitPrice(p.price())
                    .quantity(quantity)
                    .lineTotal(lineTotal)
                    .build());
        }
        if (order.getItems() == null) {
            order.setItems(new ArrayList<>());
        }
        order.getItems().clear();
        order.getItems().addAll(items);
        order.setSubtotal(subtotal);
        BigDecimal exam = order.getExamAmount() == null ? BigDecimal.ZERO : order.getExamAmount();
        order.setTotal(subtotal.add(exam));
    }

    private void requireCurrentPricesAndStock(Order order) {
        for (OrderItem item : order.getItems()) {
            ProductClient.ProductView p = cartService.fetchProduct(item.getProductId());
            requireSellable(p, item.getQuantity());
            if (p.price().compareTo(item.getUnitPrice()) != 0) {
                throw new ProductUnavailableException(
                        "Giá \"" + p.name() + "\" đã đổi, hãy nạp lại hoá đơn");
            }
        }
    }

    private static void requireSellable(ProductClient.ProductView p, int quantity) {
        if (Boolean.FALSE.equals(p.active())) {
            throw new ProductUnavailableException("Sản phẩm đã ngừng bán: " + p.name());
        }
        int stock = p.stockQuantity() == null ? 0 : p.stockQuantity();
        if (stock < quantity) {
            throw new ProductUnavailableException(
                    "Sản phẩm \"" + p.name() + "\" chỉ còn " + stock + " " + p.unit()
                            + ", không đủ " + quantity);
        }
    }

    /**
     * confirm-cash thu khoản khám mà không đi qua hoá đơn quầy: huỷ hoá đơn chờ của khoản đó.
     * Thu đúng luồng collect thì hoá đơn đã COMPLETED/PAID — bỏ qua, không huỷ đơn vừa thu.
     * Dữ liệu lạ chỉ ghi log.
     */
    @Transactional
    public void cancelPendingExamInvoiceAfterDirectPayment(UUID examPaymentId) {
        if (examPaymentId == null) {
            log.warn("Bỏ qua payment.completed thiếu paymentId");
            return;
        }

        Optional<Order> existing = orderRepository.findByExamPaymentId(examPaymentId);
        if (existing.isEmpty()) {
            return;
        }

        Order invoice = orderRepository.findByIdForUpdate(existing.get().getId()).orElse(null);
        if (invoice == null || !isPendingCounterInvoice(invoice)) {
            return;
        }

        int productLines = invoice.getItems() == null ? 0 : invoice.getItems().size();
        if (productLines > 0) {
            log.warn("Huỷ hoá đơn chờ {} vì khoản khám {} đã thu qua confirm-cash trong khi hoá đơn còn {} sản phẩm (chưa trừ kho)",
                    invoice.getOrderCode(), examPaymentId, productLines);
        } else {
            log.info("Huỷ hoá đơn chờ {} vì khoản khám {} đã thu qua confirm-cash",
                    invoice.getOrderCode(), examPaymentId);
        }
        closePendingCounterInvoice(invoice, null, "Khoản khám đã được thu tiền mặt trực tiếp", false);
    }

    /**
     * Huỷ hoá đơn chờ thanh toán. Nhả luôn khoản khám khỏi hoá đơn: UNIQUE chỉ cho một hoá đơn mỗi
     * khoản khám, không nhả thì khoản khám đó không bao giờ lập lại được hoá đơn nữa.
     * Chưa trừ kho nên không có gì để hoàn.
     */
    private void closePendingCounterInvoice(Order invoice, UUID actorId, String reason, boolean reopenExam) {
        UUID examPaymentId = invoice.getExamPaymentId();
        invoice.setStatus(OrderStatus.CANCELLED);
        invoice.setCancelledAt(Instant.now());
        invoice.setCancelReason(reason);
        invoice.setExamPaymentId(null);
        recordHistory(invoice, OrderStatus.PENDING, OrderStatus.CANCELLED, actorId,
                examPaymentId == null || !reopenExam ? reason
                        : reason + " (khoản khám " + examPaymentId + " được mở lại)");
    }

    /** Gộp các dòng cùng sản phẩm thành một dòng, giữ thứ tự nhân viên nhập. */
    private static Map<UUID, Integer> mergeLines(List<CounterInvoiceRequest.Line> lines) {
        Map<UUID, Integer> merged = new LinkedHashMap<>();
        if (lines != null) {
            for (CounterInvoiceRequest.Line line : lines) {
                merged.merge(line.productId(), line.quantity(), Integer::sum);
            }
        }
        return merged;
    }

    /** Tên tạm của hoá đơn gắn với khách có tài khoản khi chưa biết tên thật. */
    static final String DEFAULT_CUSTOMER_NAME = "Khách hàng";

    private static String counterCustomerName(String typedName, UUID customerUserId) {
        String name = blankToNull(typedName);
        if (name != null) {
            return name;
        }
        return customerUserId == null ? "Khách lẻ" : DEFAULT_CUSTOMER_NAME;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    // ---------- CN-35: khách theo dõi đơn ----------

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> listMyOrders(UUID userId, Pageable pageable) {
        Page<OrderSummaryResponse> page = orderRepository
                .findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::toSummary);

        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public OrderResponse getMyOrder(UUID userId, UUID orderId) {
        Order order = findOrThrow(orderId);
        // Không dùng 403 ở đây: trả 404 để người lạ không dò được id đơn nào có thật.
        // userId của đơn có thể NULL (hoá đơn tại quầy của khách lẻ) nên so từ phía người gọi.
        if (!userId.equals(order.getUserId())) {
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId);
        }

        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getHistory(UUID orderId, UUID requesterId, boolean isStaff) {
        Order order = findOrThrow(orderId);
        if (!isStaff && !requesterId.equals(order.getUserId())) {
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId);
        }

        return historyRepository.findByOrderIdOrderByCreatedAtAsc(orderId).stream()
                .map(h -> new OrderStatusHistoryResponse(h.getFromStatus(), h.getToStatus(),
                        h.getChangedBy(), h.getNote(), h.getCreatedAt()))
                .toList();
    }

    // ---------- CN-36: nhân viên xử lý đơn ----------

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> listAllOrders(OrderStatus status, UUID assignedTo, Pageable pageable) {
        var page = assignedTo == null
                ? orderRepository.findAllByStatus(status, pageable)
                : orderRepository.findAssignedTo(assignedTo, status, pageable);
        return PageResponse.from(page.map(this::toSummary));
    }

    /**
     * Nhân viên nhận phụ trách đơn: dùng khi người được chia đang bận hoặc vắng, hoặc đơn chưa chia cho ai.
     * Không đổi trạng thái đơn, chỉ đổi người phụ trách và ghi vào lịch sử để biết ai nhận lúc nào.
     */
    @Transactional
    public OrderResponse claim(UUID orderId, UUID staffId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));
        if (order.getChannel() == OrderChannel.COUNTER) {
            throw new InvalidOrderStateException("Hoá đơn tại quầy do nhân viên lập, không có bước nhận xử lý");
        }
        if (order.getStatus() == OrderStatus.COMPLETED || order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidOrderStateException("Đơn đã kết thúc, không cần nhận xử lý");
        }
        if (staffId.equals(order.getAssignedStaffId())) {
            return toResponse(order);   // đã là của mình, bấm lại không đổi gì
        }
        order.setAssignedStaffId(staffId);
        order.setAssignedStaffName(staffAssigner.nameOf(staffId));
        order.setAssignedAt(Instant.now());
        recordHistory(order, order.getStatus(), order.getStatus(), staffId, "Nhân viên nhận xử lý đơn");
        log.info("Đơn {} do nhân viên {} nhận xử lý", order.getOrderCode(), staffId);
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderAsStaff(UUID orderId) {
        return toResponse(findOrThrow(orderId));
    }

    /**
     * CN-37: xác nhận đơn — đây là lúc chốt bán nên trừ kho.
     *
     * VD-14: trừ kho ĐỒNG BỘ, đợi product-service trả lời rồi mới chốt. Trước đây chỉ phát sự
     * kiện rồi trả về ngay: thiếu hàng thì bên kia ghi log và bỏ qua, đơn vẫn CONFIRMED trong
     * khi kho không trừ — tức là hứa bán món không còn hàng.
     *
     * Gọi remote nằm TRONG transaction, chấp nhận có lúc product-service đã trừ xong mà
     * order-service commit hỏng. Khi đó đơn vẫn chờ xác nhận và nhân viên bấm lại: lần gọi sau
     * mang cùng orderId nên product-service nhận ra đã trừ rồi và không trừ lần hai.
     */
    @Transactional
    public OrderResponse confirm(UUID orderId, UUID staffId, String note, String bearerToken) {
        // Đơn online phải có tiền rồi mới chốt bán và trừ kho, kẻo kho bị giữ cho đơn không ai trả.
        Order pending = findOrThrow(orderId);
        if (pending.getStatus() == OrderStatus.PENDING && pending.getPaymentMethod() == PaymentMethod.ONLINE
                && pending.getPaymentStatus() != PaymentStatus.PAID) {
            throw new InvalidOrderStateException(
                    "Đơn thanh toán online chưa được thanh toán, chưa thể xác nhận");
        }

        Order order = transition(orderId, OrderStatus.CONFIRMED, staffId, note);
        order.setConfirmedAt(Instant.now());

        deductStock(order, bearerToken);

        List<OrderCompletedEvent.Line> lines = order.getItems().stream()
                .map(i -> new OrderCompletedEvent.Line(i.getProductId(), i.getQuantity()))
                .toList();

        // Sự kiện vẫn phát để service khác biết đơn đã chốt bán. product-service nghe và bỏ qua
        // vì đã trừ ở trên rồi (chống trùng theo orderId).
        eventPublisher.publishEvent(new OrderCompletedEvent(order.getId(), lines));

        return toResponse(order);
    }

    private void deductStock(Order order, String bearerToken) {
        List<ProductClient.StockDeductionRequest.Line> lines = order.getItems().stream()
                .map(i -> new ProductClient.StockDeductionRequest.Line(i.getProductId(), i.getQuantity()))
                .toList();

        try {
            var result = productClient.deductStock(
                    new ProductClient.StockDeductionRequest(order.getId(), lines), bearerToken);
            log.info("Đơn {}: đã trừ kho {} dòng hàng", order.getOrderCode(), result.applied());
        } catch (FeignException.Conflict e) {
            // Thiếu hàng: product-service không trừ dòng nào. Trả nguyên văn lời giải thích của
            // bên kia (có tên sản phẩm và số còn lại) cho nhân viên đang đứng ở quầy.
            throw new ProductUnavailableException(messageOf(e));
        } catch (FeignException.NotFound e) {
            throw new ProductUnavailableException("Có sản phẩm trong đơn không còn tồn tại");
        } catch (FeignException e) {
            // Chỉ bắt lỗi GỌI service (tắt máy, quá hạn, 5xx). Lỗi lập trình phải nổi lên thành
            // 500 để còn thấy mà sửa, không nguỵ trang thành "thử lại sau".
            throw new StockServiceUnavailableException(e);
        }
    }

    /** Lấy trường "message" trong thân lỗi của product-service; không đọc được thì nói chung chung. */
    private String messageOf(FeignException e) {
        try {
            JsonNode message = objectMapper.readTree(e.contentUTF8()).get("message");
            if (message != null && !message.asText().isBlank()) {
                return message.asText();
            }
        } catch (JacksonException ignored) {
            // Thân lỗi không phải JSON quen thuộc — dùng câu mặc định bên dưới.
        }
        return "Kho không đủ hàng cho đơn này";
    }

    @Transactional
    public OrderResponse ship(UUID orderId, UUID staffId, String note) {
        return toResponse(transition(orderId, OrderStatus.SHIPPING, staffId, note));
    }

    @Transactional
    public OrderResponse complete(UUID orderId, UUID staffId, String note) {
        Order order = transition(orderId, OrderStatus.COMPLETED, staffId, note);
        Instant now = Instant.now();
        order.setCompletedAt(now);
        // COD: giao xong là đã thu tiền. Đơn online đã trả từ trước, giữ nguyên thời điểm trả thật.
        if (order.getPaymentStatus() != PaymentStatus.PAID) {
            order.setPaymentStatus(PaymentStatus.PAID);
            order.setPaidAt(now);
        }
        return toResponse(order);
    }

    /**
     * Huỷ đơn. Khách chỉ huỷ được đơn của mình và chỉ khi còn PENDING; nhân viên huỷ được
     * cả đơn đã CONFIRMED, khi đó phải hoàn hàng về kho.
     */
    @Transactional
    public OrderResponse cancel(UUID orderId, UUID requesterId, boolean isStaff, String reason) {
        // Khoá dòng: cổng có thể đang báo "đã trả" cho đúng đơn này, huỷ không được ghi đè kết quả đó.
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (!isStaff) {
            if (!requesterId.equals(order.getUserId())) {
                throw new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId);
            }
            if (order.getChannel() == OrderChannel.COUNTER) {
                throw new InvalidOrderStateException(
                        "Hoá đơn tại quầy do nhân viên xử lý, vui lòng liên hệ nhân viên để huỷ");
            }
            if (order.getStatus() != OrderStatus.PENDING) {
                throw new InvalidOrderStateException(
                        "Đơn đã được xác nhận, vui lòng liên hệ nhân viên để huỷ");
            }
        }

        boolean needRestock = order.getStatus().stockAlreadyDeducted();

        OrderStatus from = order.getStatus();
        if (!from.canTransitionTo(OrderStatus.CANCELLED)) {
            throw new InvalidOrderStateException(
                    "Không thể huỷ đơn đang ở trạng thái " + from);
        }

        if (isPendingCounterInvoice(order)) {
            closePendingCounterInvoice(order, requesterId, reason, true);
            return toResponse(order);
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(Instant.now());
        order.setCancelReason(reason);
        recordHistory(order, from, OrderStatus.CANCELLED, requesterId, reason);
        publishStatusChanged(order, requesterId);
        if (isRefundRequired(order)) {
            order.setRefundStatus(initialRefundStatus(order));
            log.warn("Đơn {} đã thanh toán online nhưng bị huỷ — {}", order.getOrderCode(),
                    order.getRefundStatus() == RefundStatus.PENDING ? "chờ hoàn tiền tự động" : "cần hoàn tiền thủ công");
            recordHistory(order, OrderStatus.CANCELLED, OrderStatus.CANCELLED, requesterId,
                    order.getRefundStatus() == RefundStatus.PENDING
                            ? "Đơn đã thanh toán online, hệ thống sẽ hoàn tiền tự động cho khách"
                            : "Đơn đã thanh toán online, cần hoàn tiền thủ công cho khách");
        }

        if (needRestock) {
            List<OrderCancelledEvent.Line> lines = order.getItems().stream()
                    .map(i -> new OrderCancelledEvent.Line(i.getProductId(), i.getQuantity()))
                    .toList();
            eventPublisher.publishEvent(new OrderCancelledEvent(order.getId(), lines));
            log.info("Đơn {} huỷ sau khi đã trừ kho — phát sự kiện hoàn kho", order.getOrderCode());
        }

        return toResponse(order);
    }

    /** Đơn online còn chờ khách trả mà đã quá hạn. Chỉ đọc: để job hỏi cổng trước khi quyết định huỷ. */
    @Transactional(readOnly = true)
    public Optional<Order> findExpiredUnpaidOnlineOrder(UUID orderId) {
        return orderRepository.findById(orderId).filter(OrderService::isExpiredUnpaidOnline);
    }

    private static boolean isExpiredUnpaidOnline(Order order) {
        return order.getPaymentMethod() == PaymentMethod.ONLINE
                && order.getPaymentStatus() == PaymentStatus.UNPAID
                && order.getStatus() == OrderStatus.PENDING
                && order.getPaymentExpiresAt() != null
                && !order.getPaymentExpiresAt().isAfter(Instant.now());
    }

    /**
     * Huỷ một đơn online quá hạn mà vẫn chưa trả. Gọi từ job quét định kỳ, mỗi đơn một transaction riêng.
     * Xét lại điều kiện sau khi khoá dòng: khách có thể vừa trả hoặc vừa tự huỷ giữa lúc job chọn đơn
     * và lúc xử lý. Đơn PENDING chưa trừ kho nên không có gì để hoàn.
     *
     * @return true nếu đơn vừa bị huỷ, false nếu không còn thuộc diện quá hạn
     */
    @Transactional
    public boolean cancelExpiredUnpaidOrder(UUID orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (order == null || !isExpiredUnpaidOnline(order)) {
            return false;
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(Instant.now());
        order.setCancelReason("Quá hạn thanh toán online");
        recordHistory(order, OrderStatus.PENDING, OrderStatus.CANCELLED, null,
                "Tự huỷ do quá hạn thanh toán online");
        publishStatusChanged(order, null);
        log.info("Đơn {} quá hạn thanh toán online, đã tự huỷ", order.getOrderCode());
        return true;
    }

    // ---------- nội bộ ----------

    private Order transition(UUID orderId, OrderStatus target, UUID actorId, String note) {
        Order order = findOrThrow(orderId);
        OrderStatus from = order.getStatus();

        // Hoá đơn tại quầy không có bước xác nhận/giao: chờ thu tiền rồi hoàn tất một lần (collect).
        if (order.getChannel() == OrderChannel.COUNTER) {
            throw new InvalidOrderStateException(
                    "Hoá đơn tại quầy không xác nhận hay giao hàng, hãy thu tiền hoặc huỷ hoá đơn");
        }
        if (!from.canTransitionTo(target)) {
            throw new InvalidOrderStateException(
                    "Không thể chuyển đơn từ " + from + " sang " + target);
        }

        order.setStatus(target);
        recordHistory(order, from, target, actorId, note);
        publishStatusChanged(order, actorId);

        return order;
    }

    /**
     * Báo khách đơn vừa đổi trạng thái. Bỏ qua hoá đơn quầy (khách mua tại chỗ) và đơn không có tài khoản.
     * actorId trùng chủ đơn nghĩa là chính khách vừa làm, thông báo sẽ không gửi lại cho họ.
     */
    private void publishStatusChanged(Order order, UUID actorId) {
        if (order.getChannel() == OrderChannel.COUNTER || order.getUserId() == null) {
            return;
        }
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order.getId(), order.getOrderCode(),
                order.getUserId(), order.getCustomerEmail(), order.getRecipientName(), order.getStatus().name(),
                order.getPaymentMethod() == null ? null : order.getPaymentMethod().name(), order.getTotal(),
                order.getCancelReason(), isRefundRequired(order), order.getUserId().equals(actorId)));
    }

    /** Khách xác nhận đã nhận được hàng: đơn đang giao chuyển sang hoàn tất, như khi nhân viên bấm Hoàn tất. */
    @Transactional
    public OrderResponse confirmReceived(UUID userId, UUID orderId) {
        Order order = findOrThrow(orderId);
        if (!userId.equals(order.getUserId())) {
            // 404 thay vì 403: người lạ không dò được id đơn nào có thật.
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId);
        }
        if (order.getStatus() != OrderStatus.SHIPPING) {
            throw new InvalidOrderStateException("Chỉ xác nhận đã nhận hàng khi đơn đang được giao");
        }
        return complete(orderId, userId, "Khách xác nhận đã nhận hàng");
    }

    /**
     * Tự hoàn tất đơn đã giao mà khách không bấm "Đã nhận hàng". Gọi từ job quét định kỳ, mỗi đơn một transaction.
     * Khoá dòng rồi xét lại trạng thái: khách hoặc nhân viên có thể vừa hoàn tất hay huỷ đơn giữa lúc job chọn đơn
     * và lúc xử lý. Không có người thực hiện (changedBy rỗng), lịch sử ghi rõ là hệ thống tự làm.
     *
     * @return true nếu đơn vừa được hoàn tất
     */
    @Transactional
    public boolean autoCompleteShippedOrder(UUID orderId, int afterDays) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.SHIPPING || order.getChannel() == OrderChannel.COUNTER) {
            return false;
        }
        complete(orderId, null, "Tự động hoàn tất: đã giao quá " + afterDays + " ngày mà khách chưa xác nhận nhận hàng");
        log.info("Đơn {} đã giao quá {} ngày, tự hoàn tất", order.getOrderCode(), afterDays);
        return true;
    }

    private void recordHistory(Order order, OrderStatus from, OrderStatus to, UUID actorId, String note) {
        historyRepository.save(OrderStatusHistory.builder()
                .order(order)
                .fromStatus(from)
                .toStatus(to)
                .changedBy(actorId)
                .note(note)
                .build());
    }

    /**
     * Mã đơn dạng VC240825-A1B2 cho khách đọc qua điện thoại. Phần ngẫu nhiên dùng
     * SecureRandom và bỏ các ký tự dễ đọc nhầm (0/O, 1/I).
     */
    private String generateOrderCode() {
        final String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder suffix = new StringBuilder(4);
            for (int i = 0; i < 4; i++) {
                suffix.append(alphabet.charAt(secureRandom.nextInt(alphabet.length())));
            }

            String code = "VC" + LocalDate.now().format(CODE_DATE) + "-" + suffix;
            if (!orderRepository.existsByOrderCode(code)) {
                return code;
            }
        }

        // 5 lần trùng liên tiếp gần như không xảy ra; rơi vào đây thì dùng UUID cho chắc.
        return "VC" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    }

    private Order findOrThrow(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));
    }

    private OrderResponse toResponse(Order o) {
        List<OrderItemResponse> items = o.getItems().stream()
                .map(i -> new OrderItemResponse(i.getProductId(), i.getSku(), i.getProductName(),
                        i.getUnitPrice(), i.getQuantity(), i.getLineTotal()))
                .toList();

        return new OrderResponse(o.getId(), o.getOrderCode(), o.getUserId(), o.getStatus(),
                o.getChannel(), o.getPaymentMethod(), o.getPaymentStatus(),
                o.getRecipientName(), o.getRecipientPhone(), o.getShippingAddress(),
                o.getNote(), o.getSubtotal(), o.getShippingFee(), o.getExamPaymentId(), o.getExamAmount(),
                o.getTotal(), items,
                o.getCreatedAt(), o.getConfirmedAt(), o.getCompletedAt(), o.getPaidAt(), o.getPaymentExpiresAt(), o.getTransferReference(),
                o.getCancelledAt(), o.getCancelReason(), isRefundRequired(o), o.getRefundStatus(), o.getRefundedAt(), o.getRefundNote(),
                o.getAssignedStaffId(), o.getAssignedStaffName());
    }

    private OrderSummaryResponse toSummary(Order o) {
        return new OrderSummaryResponse(o.getId(), o.getOrderCode(), o.getStatus(),
                o.getChannel(), o.getPaymentMethod(), o.getPaymentStatus(),
                o.getItems().size(), o.getTotal(), o.getRecipientName(), o.getCreatedAt(), isRefundRequired(o),
                o.getAssignedStaffId(), o.getAssignedStaffName());
    }

    /** Còn nợ khách tiền: đơn đã trả mà bị huỷ, chưa hoàn (tự động hay thủ công). */
    private static boolean isRefundRequired(Order o) {
        return o.getStatus() == OrderStatus.CANCELLED && o.getPaymentStatus() == PaymentStatus.PAID
                && o.getRefundedAt() == null && o.getRefundStatus() != RefundStatus.REFUNDED;
    }

    /**
     * Đơn vừa thành "đã trả mà bị huỷ": đơn trả online thì chờ job hoàn tự động qua cổng, kiểu trả khác
     * (không đi qua cổng) thì hoàn tay.
     */
    public static RefundStatus initialRefundStatus(Order o) {
        return o.getPaymentMethod() == PaymentMethod.ONLINE ? RefundStatus.PENDING : RefundStatus.MANUAL_REQUIRED;
    }

    /**
     * Quản trị viên cho hoàn tiền tự động thử lại (ví dụ sau khi sửa cấu hình cổng hoặc cổng hết lỗi).
     */
    @Transactional
    public OrderResponse retryRefund(UUID orderId, UUID adminId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));
        if (!isRefundRequired(order)
                || (order.getRefundStatus() != RefundStatus.FAILED && order.getRefundStatus() != RefundStatus.MANUAL_REQUIRED)) {
            throw new InvalidOrderStateException("Đơn này không có khoản hoàn tiền nào cần thử lại");
        }
        order.setRefundStatus(RefundStatus.PENDING);
        order.setRefundAttempts(0);
        recordHistory(order, OrderStatus.CANCELLED, OrderStatus.CANCELLED, adminId,
                "Quản trị viên cho thử hoàn tiền tự động lại");
        return toResponse(order);
    }

    /**
     * Quản trị viên ghi nhận đã hoàn tiền cho đơn online bị huỷ. Việc trả tiền thật làm ngoài hệ thống
     * (trên cổng VNPAY hoặc chuyển khoản); ở đây chỉ ghi lại để đơn hết nhãn "cần hoàn tiền".
     */
    @Transactional
    public OrderResponse markRefunded(UUID orderId, UUID adminId, String note) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));
        if (!isRefundRequired(order)) {
            throw new InvalidOrderStateException(order.getRefundedAt() != null
                    ? "Đơn này đã được ghi nhận hoàn tiền"
                    : "Đơn này không cần hoàn tiền");
        }
        if (order.getRefundStatus() == RefundStatus.PENDING) {
            // Ghi nhận hoàn tay lúc job đang gọi cổng thì có thể hoàn cho khách hai lần.
            throw new InvalidOrderStateException(
                    "Hệ thống đang hoàn tiền tự động cho đơn này, chờ kết quả rồi mới ghi nhận hoàn tay");
        }
        order.setRefundStatus(RefundStatus.REFUNDED);
        String trimmed = note == null || note.isBlank() ? null : note.trim();
        order.setRefundedAt(Instant.now());
        order.setRefundedBy(adminId);
        order.setRefundNote(trimmed);
        recordHistory(order, OrderStatus.CANCELLED, OrderStatus.CANCELLED, adminId,
                "Đã hoàn tiền cho khách" + (trimmed == null ? "" : ": " + trimmed));
        log.info("Đơn {} đã được ghi nhận hoàn tiền", order.getOrderCode());
        return toResponse(order);
    }
}
