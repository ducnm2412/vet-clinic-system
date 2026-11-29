package com.vetclinic.order.controller;

import com.vetclinic.order.dto.MockPaymentSubmitRequest;
import com.vetclinic.order.dto.PaymentInitResponse;
import com.vetclinic.order.dto.PaymentResultResponse;
import com.vetclinic.order.security.jwt.AuthenticatedUser;
import com.vetclinic.order.service.OnlinePaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

// API thanh toán online cho đơn đặt qua giỏ hàng
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OnlinePaymentController {

    private final OnlinePaymentService onlinePaymentService;

    // Khách lấy link sang cổng thanh toán cho đơn của mình
    @PostMapping("/{id}/pay")
    public PaymentInitResponse startPayment(@PathVariable UUID id, Authentication authentication,
                                            HttpServletRequest request) {
        return onlinePaymentService.startPayment(userId(authentication), id, clientIp(request));
    }

    // Cổng gọi về báo kết quả, không cần đăng nhập vì đã kiểm chữ ký
    @PostMapping("/pay/callback")
    public PaymentResultResponse callback(@RequestBody Map<String, String> params) {
        return onlinePaymentService.handleCallback(params);
    }

    // Nhận lựa chọn của khách từ trang cổng giả lập
    @PostMapping("/pay/mock/submit")
    public PaymentResultResponse submitMock(@Valid @RequestBody MockPaymentSubmitRequest request,
                                            Authentication authentication) {
        return onlinePaymentService.submitMockPayment(userId(authentication), request);
    }

    // Nhân viên xác nhận đã nhận đủ tiền chuyển khoản QR của đơn online
    @PostMapping("/manage/{id}/confirm-payment")
    public PaymentResultResponse confirmTransferReceived(@PathVariable UUID id, Authentication authentication) {
        return onlinePaymentService.confirmTransferReceived(userId(authentication), id);
    }

    // Lấy địa chỉ IP khách, ưu tiên X-Forwarded-For từ gateway
    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = forwarded != null && !forwarded.isBlank()
                ? forwarded.split(",")[0].strip()
                : request.getRemoteAddr();
        // Chỉ chấp nhận chuỗi có dạng địa chỉ IP vì nó đi vào link thanh toán
        return ip != null && ip.length() <= 45 && ip.matches("[0-9a-fA-F:.]+") ? ip : "127.0.0.1";
    }

    private UUID userId(Authentication authentication) {
        return ((AuthenticatedUser) authentication.getPrincipal()).userId();
    }
}
