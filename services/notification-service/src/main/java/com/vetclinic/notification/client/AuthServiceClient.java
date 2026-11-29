package com.vetclinic.notification.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

// Hỏi auth-service danh sách người giữ một vai trò qua endpoint nội bộ
@FeignClient(name = "auth-service")
public interface AuthServiceClient {

    @GetMapping("/internal/users/ids")
    List<UUID> userIdsByRole(@RequestParam("role") String role,
                             @RequestHeader("X-Internal-Key") String internalKey);
}
