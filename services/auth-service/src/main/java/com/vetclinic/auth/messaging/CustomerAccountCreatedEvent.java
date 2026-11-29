package com.vetclinic.auth.messaging;

import java.util.UUID;

// Sự kiện lễ tân mở tài khoản cho khách, mang số điện thoại sang profile-service
public record CustomerAccountCreatedEvent(UUID userId, String email, String fullName, String phone) {
}
