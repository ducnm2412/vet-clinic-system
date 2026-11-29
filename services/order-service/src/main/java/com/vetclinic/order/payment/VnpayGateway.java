package com.vetclinic.order.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vetclinic.order.domain.Order;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.io.IOException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

// Cổng VNPAY phiên bản 2.1.0, ký HMAC-SHA512 trên các tham số vnp đã sắp theo tên
@Component
@ConditionalOnProperty(name = "order.vnpay.enabled", havingValue = "true")
public class VnpayGateway implements OnlinePaymentGateway {

    static final String HASH = "vnp_SecureHash";
    static final String HASH_TYPE = "vnp_SecureHashType";

    // VNPAY dùng giờ Việt Nam
    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(VN);

    // Thời gian trả mặc định khi đơn không có hạn riêng
    private static final Duration DEFAULT_WINDOW = Duration.ofMinutes(15);

    private final String tmnCode;
    private final byte[] hashSecret;
    private final String payUrl;
    private final String returnUrl;
    private final String queryUrl;
    private final String serverIp;
    private final ObjectMapper objectMapper;
    private final VnpayHttp http;

    // Hàm khởi tạo dùng cho test, không gọi mạng
    public VnpayGateway(String tmnCode, String hashSecret, String payUrl, String returnUrl) {
        this(tmnCode, hashSecret, payUrl, returnUrl, "https://sandbox.vnpayment.vn/merchant_webapi/api/transaction",
                "127.0.0.1", new ObjectMapper(), (url, json) -> {
                    throw new IOException("Chưa cấu hình kết nối tới VNPAY");
                });
    }

    @Autowired
    public VnpayGateway(@Value("${order.vnpay.tmn-code:}") String tmnCode,
                        @Value("${order.vnpay.hash-secret:}") String hashSecret,
                        @Value("${order.vnpay.pay-url:https://sandbox.vnpayment.vn/paymentv2/vpcpay.html}") String payUrl,
                        @Value("${order.vnpay.return-url:}") String returnUrl,
                        @Value("${order.vnpay.query-url:https://sandbox.vnpayment.vn/merchant_webapi/api/transaction}") String queryUrl,
                        @Value("${order.vnpay.server-ip:127.0.0.1}") String serverIp,
                        ObjectMapper objectMapper,
                        VnpayHttp http) {
        requireText(tmnCode, "order.vnpay.tmn-code");
        requireText(hashSecret, "order.vnpay.hash-secret");
        requireText(payUrl, "order.vnpay.pay-url");
        requireText(returnUrl, "order.vnpay.return-url");
        this.tmnCode = tmnCode.strip();
        this.hashSecret = hashSecret.strip().getBytes(StandardCharsets.UTF_8);
        this.payUrl = payUrl.strip();
        this.returnUrl = returnUrl.strip();
        this.queryUrl = queryUrl.strip();
        this.serverIp = serverIp.strip();
        this.objectMapper = objectMapper;
        this.http = http;
    }

    private static void requireText(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(property + " phải được đặt khi bật cổng thanh toán VNPAY");
        }
    }

    @Override
    public String buildPaymentUrl(Order order, String txnRef, String clientIp) {
        return buildPaymentUrl(order, txnRef, clientIp, Instant.now());
    }

    String buildPaymentUrl(Order order, String txnRef, String clientIp, Instant now) {
        Instant expires = order.getPaymentExpiresAt() != null && order.getPaymentExpiresAt().isAfter(now)
                ? order.getPaymentExpiresAt()
                : now.plus(DEFAULT_WINDOW);

        // Dùng mốc tạo link đã lưu, chưa có thì lấy thời điểm hiện tại
        Instant created = order.getGatewayTxnCreatedAt() != null ? order.getGatewayTxnCreatedAt() : now;

        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        // VNPAY nhận số tiền nhân 100
        params.put("vnp_Amount", order.getTotal().setScale(0, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                .toPlainString());
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", "Thanh toan don hang " + asciiOnly(order.getOrderCode()));
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", clientIp);
        params.put("vnp_CreateDate", STAMP.format(created));
        params.put("vnp_ExpireDate", STAMP.format(expires));

        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (!query.isEmpty()) {
                query.append('&');
            }
            query.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
        }
        return payUrl + "?" + query + "&" + HASH + "=" + sign(params);
    }

    @Override
    public GatewayResult verifyCallback(Map<String, String> params) {
        if (params == null || params.get(HASH) == null || params.get(HASH).isBlank()) {
            throw new InvalidGatewaySignatureException("Thiếu chữ ký VNPAY");
        }
        Map<String, String> signed = new TreeMap<>(params);
        signed.remove(HASH);
        signed.remove(HASH_TYPE);

        byte[] expected = sign(signed).getBytes(StandardCharsets.UTF_8);
        byte[] actual = params.get(HASH).strip().toLowerCase().getBytes(StandardCharsets.UTF_8);
        // So sánh thời gian không đổi để không lộ chữ ký qua độ trễ
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new InvalidGatewaySignatureException("Chữ ký VNPAY không hợp lệ");
        }
        // Từ chối kết quả của terminal khác dù chữ ký đúng
        if (!tmnCode.equals(params.get("vnp_TmnCode"))) {
            throw new InvalidGatewaySignatureException("Kết quả VNPAY không thuộc terminal này");
        }

        String txnRef = params.get("vnp_TxnRef");
        if (txnRef == null || txnRef.isBlank()) {
            throw new InvalidGatewaySignatureException("Kết quả VNPAY thiếu mã giao dịch");
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(params.get("vnp_Amount")).movePointLeft(2);
        } catch (RuntimeException e) {
            throw new InvalidGatewaySignatureException("Số tiền từ VNPAY không hợp lệ");
        }
        // Thành công khi mã phản hồi và trạng thái giao dịch đều là 00
        boolean success = "00".equals(params.get("vnp_ResponseCode"))
                && "00".equals(params.get("vnp_TransactionStatus"));
        return new GatewayResult(txnRef, amount, success, params.get("vnp_TransactionNo"));
    }

    // Hỏi VNPAY trạng thái giao dịch qua API querydr có ký HMAC-SHA512
    @Override
    public Optional<GatewayResult> queryTransaction(Order order) {
        if (order.getGatewayTxnRef() == null || order.getGatewayTxnCreatedAt() == null) {
            // Chưa cấp link thì không có gì để hỏi
            return Optional.empty();
        }
        String txnRef = order.getGatewayTxnRef();
        String requestId = UUID.randomUUID().toString().replace("-", "");
        String transactionDate = STAMP.format(order.getGatewayTxnCreatedAt());
        String createDate = STAMP.format(Instant.now());
        String orderInfo = "Truy van giao dich " + asciiOnly(order.getOrderCode());

        Map<String, String> body = new LinkedHashMap<>();
        body.put("vnp_RequestId", requestId);
        body.put("vnp_Version", "2.1.0");
        body.put("vnp_Command", "querydr");
        body.put("vnp_TmnCode", tmnCode);
        body.put("vnp_TxnRef", txnRef);
        body.put("vnp_OrderInfo", orderInfo);
        body.put("vnp_TransactionDate", transactionDate);
        body.put("vnp_CreateDate", createDate);
        body.put("vnp_IpAddr", serverIp);
        body.put(HASH, hmac(String.join("|", requestId, "2.1.0", "querydr", tmnCode, txnRef,
                transactionDate, createDate, serverIp, orderInfo)));

        JsonNode response;
        try {
            response = objectMapper.readTree(http.postJson(queryUrl, objectMapper.writeValueAsString(body)));
        } catch (IOException e) {
            throw new GatewayQueryException("Không hỏi được VNPAY về giao dịch " + txnRef, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GatewayQueryException("Bị ngắt khi hỏi VNPAY về giao dịch " + txnRef, e);
        }

        // Kiểm chữ ký phản hồi trước khi tin
        String signedData = String.join("|", text(response, "vnp_ResponseId"), text(response, "vnp_Command"),
                text(response, "vnp_ResponseCode"), text(response, "vnp_Message"), text(response, "vnp_TmnCode"),
                text(response, "vnp_TxnRef"), text(response, "vnp_Amount"), text(response, "vnp_BankCode"),
                text(response, "vnp_PayDate"), text(response, "vnp_TransactionNo"),
                text(response, "vnp_TransactionType"), text(response, "vnp_TransactionStatus"),
                text(response, "vnp_OrderInfo"), text(response, "vnp_PromotionCode"),
                text(response, "vnp_PromotionAmount"));
        if (!MessageDigest.isEqual(hmac(signedData).getBytes(StandardCharsets.UTF_8),
                text(response, HASH).strip().toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            throw new GatewayQueryException("Phản hồi của VNPAY về giao dịch " + txnRef + " sai chữ ký");
        }

        String responseCode = text(response, "vnp_ResponseCode");
        if ("91".equals(responseCode)) {
            return Optional.empty();
        }
        if (!"00".equals(responseCode)) {
            throw new GatewayQueryException("VNPAY trả mã " + responseCode + " khi hỏi giao dịch " + txnRef);
        }
        if (!tmnCode.equals(text(response, "vnp_TmnCode")) || !txnRef.equals(text(response, "vnp_TxnRef"))) {
            throw new GatewayQueryException("Phản hồi của VNPAY không phải của giao dịch " + txnRef);
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(text(response, "vnp_Amount")).movePointLeft(2);
        } catch (RuntimeException e) {
            throw new GatewayQueryException("Số tiền trong phản hồi của VNPAY không hợp lệ");
        }
        // Chỉ tính là đã trả khi là giao dịch thanh toán và trạng thái 00
        String type = text(response, "vnp_TransactionType");
        boolean paid = "00".equals(text(response, "vnp_TransactionStatus")) && (type.isEmpty() || "01".equals(type));
        return Optional.of(new GatewayResult(txnRef, amount, paid, text(response, "vnp_TransactionNo")));
    }

    // Hoàn toàn phần qua API refund của VNPAY
    // Lỗi tạm thời thì ném lỗi để thử lại, bị từ chối hẳn thì trả thất bại
    @Override
    public Optional<RefundResult> refund(Order order) {
        if (order.getGatewayTxnRef() == null || order.getGatewayTxnCreatedAt() == null) {
            return Optional.of(new RefundResult(false, null,
                    "Đơn thiếu mã giao dịch VNPAY nên không hoàn tự động được"));
        }
        String txnRef = order.getGatewayTxnRef();
        String requestId = UUID.randomUUID().toString().replace("-", "");
        String transactionType = "02";
        String amount = order.getTotal().setScale(0, RoundingMode.HALF_UP).movePointRight(2).toPlainString();
        String transactionNo = order.getGatewayTransactionNo() == null ? "" : order.getGatewayTransactionNo();
        String transactionDate = STAMP.format(order.getGatewayTxnCreatedAt());
        String createBy = "system";
        String createDate = STAMP.format(Instant.now());
        String orderInfo = "Hoan tien don hang " + asciiOnly(order.getOrderCode());

        Map<String, String> body = new LinkedHashMap<>();
        body.put("vnp_RequestId", requestId);
        body.put("vnp_Version", "2.1.0");
        body.put("vnp_Command", "refund");
        body.put("vnp_TmnCode", tmnCode);
        body.put("vnp_TransactionType", transactionType);
        body.put("vnp_TxnRef", txnRef);
        body.put("vnp_Amount", amount);
        body.put("vnp_OrderInfo", orderInfo);
        body.put("vnp_TransactionNo", transactionNo);
        body.put("vnp_TransactionDate", transactionDate);
        body.put("vnp_CreateBy", createBy);
        body.put("vnp_CreateDate", createDate);
        body.put("vnp_IpAddr", serverIp);
        body.put(HASH, hmac(String.join("|", requestId, "2.1.0", "refund", tmnCode, transactionType, txnRef,
                amount, transactionNo, transactionDate, createBy, createDate, serverIp, orderInfo)));

        JsonNode response;
        try {
            response = objectMapper.readTree(http.postJson(queryUrl, objectMapper.writeValueAsString(body)));
        } catch (IOException e) {
            throw new GatewayQueryException("Không gọi được VNPAY để hoàn giao dịch " + txnRef, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GatewayQueryException("Bị ngắt khi gọi VNPAY hoàn giao dịch " + txnRef, e);
        }

        String signedData = String.join("|", text(response, "vnp_ResponseId"), text(response, "vnp_Command"),
                text(response, "vnp_ResponseCode"), text(response, "vnp_Message"), text(response, "vnp_TmnCode"),
                text(response, "vnp_TxnRef"), text(response, "vnp_Amount"), text(response, "vnp_BankCode"),
                text(response, "vnp_PayDate"), text(response, "vnp_TransactionNo"),
                text(response, "vnp_TransactionType"), text(response, "vnp_TransactionStatus"),
                text(response, "vnp_OrderInfo"));
        if (!MessageDigest.isEqual(hmac(signedData).getBytes(StandardCharsets.UTF_8),
                text(response, HASH).strip().toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            throw new GatewayQueryException("Phản hồi hoàn tiền của VNPAY cho giao dịch " + txnRef + " sai chữ ký");
        }

        String responseCode = text(response, "vnp_ResponseCode");
        if ("00".equals(responseCode)) {
            return Optional.of(new RefundResult(true, text(response, "vnp_TransactionNo"), text(response, "vnp_Message")));
        }
        if ("94".equals(responseCode) || "99".equals(responseCode)) {
            throw new GatewayQueryException("VNPAY trả mã " + responseCode + " khi hoàn giao dịch " + txnRef);
        }
        return Optional.of(new RefundResult(false, null,
                "VNPAY từ chối hoàn (mã " + responseCode + "): " + text(response, "vnp_Message")));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText();
    }

    // Tính chữ ký cho tập tham số, bỏ tham số rỗng
    String sign(Map<String, String> params) {
        StringBuilder data = new StringBuilder();
        for (Map.Entry<String, String> e : new TreeMap<>(params).entrySet()) {
            String value = e.getValue();
            if (value == null || value.isEmpty() || HASH.equals(e.getKey()) || HASH_TYPE.equals(e.getKey())) {
                continue;
            }
            if (!data.isEmpty()) {
                data.append('&');
            }
            data.append(e.getKey()).append('=').append(encode(value));
        }
        return hmac(data.toString());
    }

    private String hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(hashSecret, "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không ký được dữ liệu VNPAY", e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.US_ASCII);
    }

    // Chuyển nội dung sang không dấu, bỏ ký tự đặc biệt
    static String asciiOnly(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D');
        return plain.replaceAll("[^A-Za-z0-9 ]", "");
    }
}
