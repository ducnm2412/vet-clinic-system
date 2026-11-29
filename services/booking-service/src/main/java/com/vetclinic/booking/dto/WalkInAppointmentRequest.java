package com.vetclinic.booking.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

// Lễ tân đặt lịch hộ khách tại quầy, thông tin khách nằm trong thân request
public record WalkInAppointmentRequest(
        @NotNull UUID customerUserId,
        // Email khách để báo khi admin xếp lịch, không bắt buộc
        @Email @Size(max = 255) String customerEmail,
        @NotNull @Valid AppointmentRequest appointment
) {
}
