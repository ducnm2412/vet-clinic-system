package com.vetclinic.auth.messaging;

import java.util.List;
import java.util.UUID;

// Sự kiện tài khoản bị khoá hoặc mở khoá, kèm danh sách vai trò của người đó
public record UserStatusChangedEvent(UUID userId, List<String> roles, boolean locked) {
}
