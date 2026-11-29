package com.vetclinic.profile.messaging;

import java.util.UUID;

// Sự kiện tài khoản nhân viên vừa được tạo, nhận từ auth-service
public record StaffAccountCreatedEvent(UUID userId, String email, String fullName, String role) {
}
