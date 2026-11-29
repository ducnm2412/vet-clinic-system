package com.vetclinic.booking.messaging;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

// Sự kiện báo khách về lịch đặt theo yêu cầu, phân loại bằng trường type
public record AppointmentNotificationEvent(
        Type type,
        UUID appointmentId,
        // Chủ lịch, để lưu thông báo trong app cho đúng người
        UUID customerUserId,
        // Có thể null, khi đó chỉ bỏ qua phần gửi email
        String customerEmail,
        String petName,
        String serviceName,
        String reason,
        // Tên bác sĩ phụ trách, null khi chưa xếp hoặc không tra được
        String doctorName,
        // Giờ hiện hành của lịch: giờ mong muốn, giờ đã chốt hoặc giờ đề xuất
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        // Giờ khách chọn ban đầu, để thư đề xuất so sánh được
        LocalDate preferredDate,
        LocalTime preferredTime,
        // Bác sĩ đã nhận lịch, để báo cho bác sĩ, null khi chưa có
        UUID doctorUserId
) {

    public enum Type {
        // Phòng khám đã nhận yêu cầu, chưa có bác sĩ
        REQUEST_RECEIVED,
        // Đã xếp bác sĩ
        CONFIRMED,
        // Đề xuất giờ khác, chờ khách trả lời
        PROPOSAL,
        // Phòng khám huỷ lịch
        CANCELLED_BY_CLINIC,
        // Khách tự huỷ lịch đã xếp, chỉ báo cho bác sĩ
        CANCELLED_BY_CUSTOMER,
        // Phòng khám huỷ yêu cầu vì đã quá giờ khách chọn
        CANCELLED_OVERDUE
    }
}
