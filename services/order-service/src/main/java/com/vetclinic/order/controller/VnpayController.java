package com.vetclinic.order.controller;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.vetclinic.order.dto.PaymentResultResponse;
import com.vetclinic.order.payment.GatewayUnavailableException;
import com.vetclinic.order.payment.InvalidGatewaySignatureException;
import com.vetclinic.order.payment.VnpayGateway;
import com.vetclinic.order.service.OnlinePaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Nhận IPN và trang trả về của VNPAY, tin cậy dựa vào chữ ký
@Slf4j
@RestController
@RequestMapping("/orders/pay/vnpay")
@RequiredArgsConstructor
public class VnpayController {

    private final OnlinePaymentService onlinePaymentService;
    private final ObjectProvider<VnpayGateway> vnpay;

    // Phản hồi IPN theo đúng định dạng VNPAY yêu cầu
    public record IpnResponse(@JsonProperty("RspCode") String rspCode, @JsonProperty("Message") String message) {
    }

    // VNPAY gọi IPN báo kết quả giao dịch, mã trả về quyết định có gọi lại hay không
    @GetMapping("/ipn")
    public IpnResponse ipn(@RequestParam Map<String, String> params) {
        if (vnpay.getIfAvailable() == null) {
            return new IpnResponse("99", "VNPAY is not enabled");
        }
        try {
            return switch (onlinePaymentService.handleCallback(params).outcome()) {
                case PAID, FAILED -> new IpnResponse("00", "Confirm Success");
                case ALREADY_PAID -> new IpnResponse("02", "Order already confirmed");
                case UNKNOWN_TRANSACTION -> new IpnResponse("01", "Order not found");
                case AMOUNT_MISMATCH -> new IpnResponse("04", "Invalid amount");
            };
        } catch (InvalidGatewaySignatureException e) {
            return new IpnResponse("97", "Invalid Checksum");
        } catch (RuntimeException e) {
            // Trả 99 để VNPAY gọi lại sau vì giao dịch đã rollback
            log.error("Lỗi khi xử lý IPN của VNPAY", e);
            return new IpnResponse("99", "Unknown error");
        }
    }

    // Ghi nhận kết quả từ tham số trả về của khách, phòng khi IPN chưa tới
    @GetMapping("/return")
    public PaymentResultResponse returned(@RequestParam Map<String, String> params) {
        if (vnpay.getIfAvailable() == null) {
            throw new GatewayUnavailableException();
        }
        return onlinePaymentService.handleCallback(params);
    }
}
