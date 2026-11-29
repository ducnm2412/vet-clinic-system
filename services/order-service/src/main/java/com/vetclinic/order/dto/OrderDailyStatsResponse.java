package com.vetclinic.order.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// Số liệu đơn hàng trong một ngày theo giờ Việt Nam
public record OrderDailyStatsResponse(
        LocalDate date,
        long ordersCreated,
        long ordersCompleted,
        long ordersCancelled,
        BigDecimal revenue
) {
}
