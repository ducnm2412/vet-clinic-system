package com.vetclinic.booking.dto;

import com.vetclinic.booking.domain.AppointmentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AppointmentDetailResponse(
        UUID id,
        UUID slotId,
        // Bác sĩ phụ trách, lấy từ slot để khách biết mình được xếp cho ai
        UUID doctorUserId,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        UUID customerUserId,
        UUID petId,
        // Tên dịch vụ trả kèm, null khi khách không chọn
        UUID serviceId,
        String serviceName,
        // Dịch vụ và giá dùng để tính tiền khám, không chọn thì lấy dịch vụ mặc định
        // Null khi chưa có giá hoặc không tìm được dịch vụ mặc định
        String billingServiceName,
        BigDecimal billingServicePrice,
        String reason,
        AppointmentStatus status,
        Instant createdAt,
        Instant updatedAt,
        LocalDate proposedDate,
        LocalTime proposedStartTime,
        LocalDate preferredDate,
        LocalTime preferredStartTime,
        PetResponse pet
) {
}
