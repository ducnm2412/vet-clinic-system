package com.vetclinic.product.dto;

import java.util.UUID;

// Kết quả trừ kho, applied là số dòng vừa trừ
public record StockDeductionResponse(UUID orderId, int applied) {
}
