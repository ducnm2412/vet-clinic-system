package com.vetclinic.booking.domain;

public enum AppointmentStatus {
    PENDING,
    // Khách đã gửi yêu cầu, chờ admin xếp bác sĩ, chưa có slot
    AWAITING_ASSIGNMENT,
    // Admin đã đề xuất giờ khác, chờ khách đồng ý hoặc huỷ
    AWAITING_CUSTOMER,
    CONFIRMED,
    CANCELLED,
    COMPLETED,
    NO_SHOW
}
