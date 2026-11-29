package com.vetclinic.pet.messaging;

import java.util.UUID;

// Sự kiện auth-service phát khi một tài khoản bị xóa
public record UserDeletedEvent(UUID userId) {
}
