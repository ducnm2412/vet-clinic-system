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

// Đặt hàng và xử lý đơn hàng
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
    // Dùng để đọc thông báo lỗi 409 từ product-service
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    // Cổng thanh toán online, rỗng khi chưa bật cổng nào
    private final ObjectProvider<OnlinePaymentGateway> onlineGateway;
    private final StaffAssigner staffAssigner;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${order.shipping-fee}")
    private BigDecimal shippingFee;

    // Thời hạn trả tiền của đơn online tính từ lúc đặt
    @Value("${order.online-payment-timeout-minutes}")
    private long onlinePaymentTimeoutMinutes;

    // Đặt hàng

    public OrderResponse checkout(UUID userId, CheckoutRequest request) {
        return checkout(userId, null, request);
    }

    @Transactional
    public OrderResponse checkout(UUID userId, String customerEmail, CheckoutRequest request) {
        // Không cho đặt đơn online khi chưa có cổng thanh toán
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
            // Đặt hạn thanh toán cho đơn online
            order.setPaymentExpiresAt(Instant.now().plus(Duration.ofMinutes(onlinePaymentTimeoutMinutes)));
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();

        for (CartItem cartItem : cart.getItems()) {
            // Lấy giá và tồn kho từ product-service, không tin số liệu từ client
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

        // Làm rỗng giỏ sau khi tạo đơn
        cart.getItems().clear();
        cartRepository.save(cart);

        log.info("Đã tạo đơn {} cho user {} — {} dòng hàng, tổng {}",
                order.getOrderCode(), userId, items.size(), order.getTotal());

        // Đơn online chưa trả thì chưa báo nhân viên
        if (order.getPaymentMethod() != PaymentMethod.ONLINE) {
            staffAssigner.assign(order);
            eventPublisher.publishEvent(OrderPlacedEvents.of(order));
        }

        return toResponse(order);
    }

    // Hoá đơn gộp tại quầy

    // Lập và thu hoá đơn quầy trong một lần, mọi số liệu lấy từ server
    // Trừ kho đặt sau cùng vì đây là bước không rollback được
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
                // Mã giao dịch chỉ dùng cho chuyển khoản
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
            // Ràng buộc UNIQUE chặn hai hoá đơn cho cùng một khoản khám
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

    // Kiểm khoản khám có thật, đã có số tiền, đang chờ thu và chưa nằm trong hoá đơn nào
    private PaymentClient.PaymentView loadPayableExam(UUID examPaymentId, String bearerToken) {
        Optional<Order> existing = orderRepository.findByExamPaymentId(examPaymentId);
        if (existing.isPresent()) {
            // Hoá đơn chờ còn trống thì được thay bằng hoá đơn thu ngay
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

    // Hoá đơn chờ thanh toán của khoản khám

    // Lập hoá đơn chờ cho khoản khám nếu chưa có, mỗi khoản khám chỉ một hoá đơn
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

    // Lấy hoá đơn của khoản khám, chưa có thì lập bù
    @Transactional
    public OrderResponse getOrCreateExamInvoice(UUID examPaymentId, String bearerToken) {
        Optional<Order> existing = orderRepository.findByExamPaymentId(examPaymentId);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        PaymentClient.PaymentView payment = fetchPayableExam(examPaymentId, bearerToken);
        return toResponse(createExamInvoiceIfAbsent(examPaymentId, payment.customerUserId(), payment.amount()));
    }

    // Điền tên và số điện thoại khách vào chỗ còn trống của hoá đơn chờ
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

    // Thay sản phẩm trên hoá đơn chờ, chưa trừ kho, có khoá dòng
    @Transactional
    public OrderResponse replaceCounterItems(UUID orderId, List<CounterInvoiceRequest.Line> lines) {
        Order order = requirePendingUnpaidCounter(orderId);
        replaceLines(order, lines);
        return toResponse(order);
    }

    // Thu tiền hoá đơn chờ: kiểm lại giá và kho, trừ kho rồi chốt đơn
    @Transactional
    public OrderResponse collectCounterInvoice(UUID orderId, UUID staffId,
                                               CollectCounterInvoiceRequest request, String bearerToken) {
        Order order = requirePendingUnpaidCounter(orderId);
        requireCurrentPricesAndStock(order);
        if (order.getExamPaymentId() != null) {
            // Kiểm lại khoản khám chưa bị thu theo đường khác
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

    // Chụp giá hiện tại vào hoá đơn, chưa trừ kho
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

    // Khoản khám thu ngoài hoá đơn quầy thì huỷ hoá đơn chờ tương ứng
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

    // Huỷ hoá đơn chờ và nhả khoản khám để có thể lập hoá đơn lại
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

    // Gộp các dòng cùng sản phẩm, giữ thứ tự nhập
    private static Map<UUID, Integer> mergeLines(List<CounterInvoiceRequest.Line> lines) {
        Map<UUID, Integer> merged = new LinkedHashMap<>();
        if (lines != null) {
            for (CounterInvoiceRequest.Line line : lines) {
                merged.merge(line.productId(), line.quantity(), Integer::sum);
            }
        }
        return merged;
    }

    // Tên tạm khi chưa biết tên thật của khách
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

    // Khách theo dõi đơn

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
        // Trả 404 thay vì 403, so từ phía người gọi vì userId của đơn có thể null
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

    // Nhân viên xử lý đơn

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> listAllOrders(OrderStatus status, UUID assignedTo, Pageable pageable) {
        var page = assignedTo == null
                ? orderRepository.findAllByStatus(status, pageable)
                : orderRepository.findAssignedTo(assignedTo, status, pageable);
        return PageResponse.from(page.map(this::toSummary));
    }

    // Nhân viên nhận phụ trách đơn và ghi vào lịch sử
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
            return toResponse(order); // Đã là người phụ trách thì không đổi gì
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

    // Xác nhận đơn và trừ kho đồng bộ qua product-service
    // Gọi lại với cùng orderId không bị trừ kho hai lần
    @Transactional
    public OrderResponse confirm(UUID orderId, UUID staffId, String note, String bearerToken) {
        // Đơn online phải trả tiền rồi mới được xác nhận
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

        // Vẫn phát sự kiện để các service khác biết đơn đã chốt bán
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
            // Thiếu hàng thì trả nguyên lời giải thích của product-service
            throw new ProductUnavailableException(messageOf(e));
        } catch (FeignException.NotFound e) {
            throw new ProductUnavailableException("Có sản phẩm trong đơn không còn tồn tại");
        } catch (FeignException e) {
            // Chỉ bắt lỗi khi gọi service, lỗi lập trình để nổi lên thành 500
            throw new StockServiceUnavailableException(e);
        }
    }

    // Lấy trường message trong thân lỗi của product-service
    private String messageOf(FeignException e) {
        try {
            JsonNode message = objectMapper.readTree(e.contentUTF8()).get("message");
            if (message != null && !message.asText().isBlank()) {
                return message.asText();
            }
        } catch (JacksonException ignored) {
            // Thân lỗi không đọc được thì dùng câu mặc định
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
        // Đơn COD giao xong thì ghi nhận đã thu tiền
        if (order.getPaymentStatus() != PaymentStatus.PAID) {
            order.setPaymentStatus(PaymentStatus.PAID);
            order.setPaidAt(now);
        }
        return toResponse(order);
    }

    // Huỷ đơn, khách chỉ huỷ được đơn PENDING của mình, nhân viên huỷ thì hoàn kho
    @Transactional
    public OrderResponse cancel(UUID orderId, UUID requesterId, boolean isStaff, String reason) {
        // Khoá dòng để không ghi đè kết quả thanh toán cổng đang báo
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

    // Lấy đơn online quá hạn còn chờ trả để job xử lý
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

    // Huỷ đơn online quá hạn chưa trả, xét lại điều kiện sau khi khoá dòng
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

    // Hàm nội bộ

    private Order transition(UUID orderId, OrderStatus target, UUID actorId, String note) {
        Order order = findOrThrow(orderId);
        OrderStatus from = order.getStatus();

        // Hoá đơn quầy không đi qua bước xác nhận và giao hàng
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

    // Báo khách khi đơn đổi trạng thái, bỏ qua hoá đơn quầy và đơn không có tài khoản
    private void publishStatusChanged(Order order, UUID actorId) {
        if (order.getChannel() == OrderChannel.COUNTER || order.getUserId() == null) {
            return;
        }
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order.getId(), order.getOrderCode(),
                order.getUserId(), order.getCustomerEmail(), order.getRecipientName(), order.getStatus().name(),
                order.getPaymentMethod() == null ? null : order.getPaymentMethod().name(), order.getTotal(),
                order.getCancelReason(), isRefundRequired(order), order.getUserId().equals(actorId)));
    }

    // Khách xác nhận đã nhận hàng thì hoàn tất đơn
    @Transactional
    public OrderResponse confirmReceived(UUID userId, UUID orderId) {
        Order order = findOrThrow(orderId);
        if (!userId.equals(order.getUserId())) {
            // Trả 404 để người lạ không dò được id đơn
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId);
        }
        if (order.getStatus() != OrderStatus.SHIPPING) {
            throw new InvalidOrderStateException("Chỉ xác nhận đã nhận hàng khi đơn đang được giao");
        }
        return complete(orderId, userId, "Khách xác nhận đã nhận hàng");
    }

    // Tự hoàn tất đơn đã giao lâu mà khách không xác nhận, có khoá dòng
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

    // Sinh mã đơn dễ đọc, bỏ các ký tự dễ nhầm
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

        // Trùng mã liên tiếp thì dùng UUID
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

    // Đơn đã trả mà bị huỷ và chưa hoàn tiền
    private static boolean isRefundRequired(Order o) {
        return o.getStatus() == OrderStatus.CANCELLED && o.getPaymentStatus() == PaymentStatus.PAID
                && o.getRefundedAt() == null && o.getRefundStatus() != RefundStatus.REFUNDED;
    }

    // Trạng thái hoàn tiền ban đầu: trả online thì hoàn tự động, còn lại hoàn tay
    public static RefundStatus initialRefundStatus(Order o) {
        return o.getPaymentMethod() == PaymentMethod.ONLINE ? RefundStatus.PENDING : RefundStatus.MANUAL_REQUIRED;
    }

    // Quản trị viên cho hoàn tiền tự động thử lại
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

    // Quản trị viên ghi nhận đã hoàn tiền thủ công cho đơn bị huỷ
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
            // Không cho ghi nhận hoàn tay khi job đang hoàn tự động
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
