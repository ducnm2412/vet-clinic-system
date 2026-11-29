package com.vetclinic.staff.messaging;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

// Sự kiện ca trực được thêm hoặc bỏ, booking-service dùng để mở hoặc đóng giờ khám
public record ShiftChangedEvent(UUID userId, LocalDate date, LocalTime startTime, LocalTime endTime, boolean added) {

    public static ShiftChangedEvent added(UUID userId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        return new ShiftChangedEvent(userId, date, startTime, endTime, true);
    }

    public static ShiftChangedEvent removed(UUID userId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        return new ShiftChangedEvent(userId, date, startTime, endTime, false);
    }
}
