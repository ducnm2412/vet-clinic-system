package com.vetclinic.notification.messaging;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

// Sự kiện thông báo lịch hẹn từ booking-service, type để dạng chuỗi để chịu được loại mới
public record AppointmentNotificationEvent(
        String type,
        UUID appointmentId,
        // Chủ lịch, có thể null với booking-service bản cũ
        UUID customerUserId,
        String customerEmail,
        String petName,
        String serviceName,
        String reason,
        String doctorName,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        LocalDate preferredDate,
        LocalTime preferredTime,
        // Bác sĩ nhận lịch, null khi chưa có bác sĩ
        UUID doctorUserId
) {
}
