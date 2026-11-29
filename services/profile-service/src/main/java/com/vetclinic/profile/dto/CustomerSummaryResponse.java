package com.vetclinic.profile.dto;

import java.util.UUID;

// Tóm tắt hồ sơ khách cho bảng Khách hàng của admin; họ tên và email lấy từ auth-service
public record CustomerSummaryResponse(UUID userId, String phone, String address) {
}
