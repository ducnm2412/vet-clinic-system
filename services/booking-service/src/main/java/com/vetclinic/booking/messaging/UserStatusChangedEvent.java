package com.vetclinic.booking.messaging;

import java.util.List;
import java.util.UUID;

// Sự kiện khoá hoặc mở khoá tài khoản do auth-service phát
public record UserStatusChangedEvent(UUID userId, List<String> roles, boolean locked) {
}
