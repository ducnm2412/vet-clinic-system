package com.vetclinic.auth.messaging;

import java.util.UUID;

// Sự kiện admin tạo tài khoản bác sĩ hoặc nhân viên, mang họ tên sang profile-service
public record StaffAccountCreatedEvent(UUID userId, String email, String fullName, String role) {
}
