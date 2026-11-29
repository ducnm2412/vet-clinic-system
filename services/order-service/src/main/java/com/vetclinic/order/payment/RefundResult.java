package com.vetclinic.order.payment;

/**
 * Cổng trả lời yêu cầu hoàn tiền. reference là mã giao dịch hoàn phía cổng (để đối soát), message là lời
 * giải thích của cổng (nhất là khi từ chối).
 */
public record RefundResult(boolean success, String reference, String message) {
}
