package com.vetclinic.pet.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// Gọi product-service để lấy giá niêm yết của các thuốc vừa kê
@FeignClient(name = "product-service")
public interface ProductServiceClient {

    // Trả về giá theo đúng tên thuốc đã gửi, thuốc không có giá thì bị bỏ qua
    @PostMapping("/medications/prices")
    Map<String, BigDecimal> pricesByName(@RequestBody List<String> names,
                                         @RequestHeader("Authorization") String bearerToken);
}
