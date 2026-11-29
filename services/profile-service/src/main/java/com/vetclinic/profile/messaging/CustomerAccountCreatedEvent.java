package com.vetclinic.profile.messaging;

import java.util.UUID;

// Sự kiện tài khoản khách vừa được tạo, nhận từ auth-service
public record CustomerAccountCreatedEvent(UUID userId, String email, String fullName, String phone) {
}
