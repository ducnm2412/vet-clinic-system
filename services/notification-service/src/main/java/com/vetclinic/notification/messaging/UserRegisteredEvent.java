package com.vetclinic.notification.messaging;

import java.time.Instant;
import java.util.UUID;

// Sự kiện người dùng đăng ký, tên field phải khớp với auth-service
public record UserRegisteredEvent(UUID userId, String email, String firstName, String lastName,
                                   String verificationToken, Instant verificationTokenExpiresAt) {
}
