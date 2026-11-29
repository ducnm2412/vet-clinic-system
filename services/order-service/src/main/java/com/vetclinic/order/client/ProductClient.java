package com.vetclinic.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

// Gọi product-service để lấy giá và kiểm tồn kho, giá luôn lấy từ server
@FeignClient(name = "product-service")
public interface ProductClient {

    @GetMapping("/products/{id}")
    ProductView getProduct(@PathVariable("id") UUID id);

    // Trừ kho cho cả đơn theo kiểu tất cả hoặc không, dùng token nhân viên xác nhận
    @PostMapping("/products/stock/deduct")
    StockDeductionResponse deductStock(@RequestBody StockDeductionRequest request,
                                       @RequestHeader("Authorization") String bearerToken);

    record StockDeductionRequest(UUID orderId, List<Line> lines) {
        public record Line(UUID productId, int quantity) {
        }
    }

    record StockDeductionResponse(UUID orderId, int applied) {
    }

    // Chỉ khai các trường order-service thực sự dùng
    record ProductView(
            UUID id,
            String sku,
            String name,
            BigDecimal price,
            String unit,
            Integer stockQuantity,
            Boolean active
    ) {
    }
}
