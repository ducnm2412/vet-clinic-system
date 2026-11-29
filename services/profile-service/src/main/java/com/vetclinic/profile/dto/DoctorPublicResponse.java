package com.vetclinic.profile.dto;

import java.util.UUID;

// Thông tin bác sĩ công khai cho trang đặt lịch, cố ý không có số điện thoại
public record DoctorPublicResponse(
        UUID id,
        UUID userId,
        // Họ tên có thể null với hồ sơ cũ
        String fullName,
        String specialty,
        String bio,
        Integer yearsOfExperience,
        String photoUrl
) {
}
