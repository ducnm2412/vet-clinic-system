package com.vetclinic.booking.messaging;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

// Sự kiện thêm hoặc bỏ ca trực do staff-service phát
public record ShiftChangedEvent(UUID userId, LocalDate date, LocalTime startTime, LocalTime endTime, boolean added) {
}
