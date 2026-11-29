package com.vetclinic.order.dto;

import com.vetclinic.order.payment.MockPaymentGateway;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Tham số trang cổng giả lập gửi lại kèm lựa chọn của khách
public record MockPaymentSubmitRequest(
        @NotBlank @Size(max = 64) String txnRef,
        @NotBlank @Size(max = 20) String orderCode,
        @NotBlank @Size(max = 20) String amount,
        @NotBlank @Size(max = 128) String signature,
        @NotNull MockPaymentGateway.Outcome outcome
) {
}
