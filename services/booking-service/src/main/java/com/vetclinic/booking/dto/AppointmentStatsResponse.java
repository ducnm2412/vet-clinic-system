package com.vetclinic.booking.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Số lịch khám theo trạng thái, gộp theo ngày khám và theo bác sĩ
public record AppointmentStatsResponse(List<Daily> daily, List<ByDoctor> byDoctor) {

    public record Counts(long total, long pending, long confirmed, long completed, long cancelled, long noShow) {
    }

    public record Daily(LocalDate date, Counts counts) {
    }

    // Chỉ có mã bác sĩ, reporting-service tự tra tên
    public record ByDoctor(UUID doctorUserId, Counts counts) {
    }
}
