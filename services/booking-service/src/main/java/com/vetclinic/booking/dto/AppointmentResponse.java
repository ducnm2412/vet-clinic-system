package com.vetclinic.booking.dto;

import com.vetclinic.booking.domain.AppointmentStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AppointmentResponse(
        UUID id,
        // Để trống khi lịch còn chờ xếp bác sĩ, lúc đó ngày giờ là giờ khách mong muốn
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
        String reason,
        AppointmentStatus status,
        Instant createdAt,
        Instant updatedAt,
        // Giờ phòng khám đề xuất khi không xếp được đúng giờ khách chọn
        LocalDate proposedDate,
        LocalTime proposedStartTime,
        // Giờ khách chọn ban đầu, để so sánh với giờ đề xuất
        LocalDate preferredDate,
        LocalTime preferredStartTime
) {
}
