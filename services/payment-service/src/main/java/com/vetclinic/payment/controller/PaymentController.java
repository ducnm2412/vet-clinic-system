package com.vetclinic.payment.controller;

import com.vetclinic.payment.dto.PaymentDailyStatsResponse;
import com.vetclinic.payment.dto.PaymentResponse;
import com.vetclinic.payment.dto.SetAmountRequest;
import com.vetclinic.payment.dto.SetItemsRequest;
import com.vetclinic.payment.service.PaymentService;
import com.vetclinic.payment.service.PaymentStatsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentStatsService paymentStatsService;

    @GetMapping("/payment/payments/pending")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<PaymentResponse> listPending() {
        return paymentService.listPending();
    }

    // Lấy chi tiết một khoản thu theo id
    @GetMapping("/payment/payments/{id}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public PaymentResponse get(@PathVariable UUID id) {
        return paymentService.get(id);
    }

    @PutMapping("/payment/payments/{id}/amount")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public PaymentResponse setAmount(@PathVariable UUID id, @Valid @RequestBody SetAmountRequest request) {
        return paymentService.setAmount(id, request.amount());
    }

    // Chốt tiền theo từng dòng thuốc, tổng bằng đơn giá nhân số lượng
    @PutMapping("/payment/payments/{id}/items")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public PaymentResponse setItems(@PathVariable UUID id, @Valid @RequestBody SetItemsRequest request) {
        return paymentService.setItems(id, request);
    }

    @PutMapping("/payment/payments/{id}/confirm-cash")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public PaymentResponse confirmCash(@PathVariable UUID id) {
        return paymentService.confirmCash(id);
    }

    // Thống kê doanh thu khám theo ngày, chỉ ADMIN xem được
    @GetMapping("/payment/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public List<PaymentDailyStatsResponse> dailyStats(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return paymentStatsService.daily(from, to);
    }
}
