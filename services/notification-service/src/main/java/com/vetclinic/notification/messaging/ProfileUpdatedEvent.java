package com.vetclinic.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

// Sự kiện bác sĩ hoặc nhân viên vừa lưu hồ sơ
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProfileUpdatedEvent(UUID userId, String role) {
}
