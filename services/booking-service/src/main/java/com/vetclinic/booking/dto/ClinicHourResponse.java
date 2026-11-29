package com.vetclinic.booking.dto;

import java.time.LocalTime;

// Một mốc giờ khách có thể chọn, kèm số yêu cầu còn nhận được
public record ClinicHourResponse(LocalTime startTime, LocalTime endTime, boolean available, long remaining) {
}
