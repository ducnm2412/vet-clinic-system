package com.vetclinic.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

// Sự kiện admin vừa tạo tài khoản bác sĩ hoặc nhân viên
@JsonIgnoreProperties(ignoreUnknown = true)
public record StaffAccountCreatedEvent(UUID userId, String role) {
}
