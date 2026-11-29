package com.vetclinic.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// Số lượt và tiền khám đã thu trong một ngày theo giờ Việt Nam
public record PaymentDailyStatsResponse(LocalDate date, long payments, BigDecimal revenue) {
}
