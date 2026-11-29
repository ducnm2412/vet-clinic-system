package com.vetclinic.booking.dto;

import java.util.UUID;

// Một bác sĩ trong danh sách admin chọn khi xếp lịch: rảnh, có ca và số lịch trong ngày
public record DoctorAvailabilityResponse(
        UUID doctorUserId,
        String fullName,
        String specialty,
        boolean free,
        boolean onShift,
        long dayLoad
) {
}
