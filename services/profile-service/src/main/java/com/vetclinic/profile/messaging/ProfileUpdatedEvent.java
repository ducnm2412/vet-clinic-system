package com.vetclinic.profile.messaging;

import java.util.UUID;

// Sự kiện bác sĩ hoặc nhân viên vừa lưu hồ sơ, dùng để gỡ thông báo nhắc cập nhật
public record ProfileUpdatedEvent(UUID userId, String role) {
}
