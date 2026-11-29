package com.vetclinic.notification.messaging;

import java.time.Instant;
import java.util.UUID;

// Sự kiện yêu cầu đặt lại mật khẩu, tên field phải khớp với auth-service
public record PasswordResetRequestedEvent(UUID userId, String email, String firstName, String resetToken,
                                          Instant resetTokenExpiresAt) {
}
