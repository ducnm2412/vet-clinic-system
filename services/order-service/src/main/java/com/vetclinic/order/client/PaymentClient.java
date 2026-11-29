package com.vetclinic.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.util.UUID;

// Đọc khoản khám từ payment-service để gộp vào hoá đơn quầy, dùng token nhân viên
@FeignClient(name = "payment-service")
public interface PaymentClient {

    @GetMapping("/payment/payments/{id}")
    PaymentView getPayment(@PathVariable("id") UUID id, @RequestHeader("Authorization") String bearerToken);

    // Chỉ khai các trường cần dùng, status để kiểu chuỗi cho khỏi đồng bộ enum
    record PaymentView(UUID id, UUID customerUserId, BigDecimal amount, String status) {
    }
}
