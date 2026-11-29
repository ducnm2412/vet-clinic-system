package com.vetclinic.staff.dto;

import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

// DTO cho chấm công và giờ công
public final class Attendance {

    private Attendance() {
    }

    public record Request(@Size(max = 500) String note) {
    }

    // Một ngày công kèm ca được xếp và số phút đi muộn, về sớm
    public record Record(
            UUID id,
            UUID userId,
            LocalDate date,
            Instant checkInAt,
            Instant checkOutAt,
            long workedMinutes,
            LocalTime shiftStart,
            LocalTime shiftEnd,
            long lateMinutes,
            long earlyLeaveMinutes,
            String note,
            // Đánh dấu giờ ra do hệ thống tự điền
            boolean autoClosed
    ) {
    }

    // Tổng hợp giờ công theo từng người trong một kỳ
    public record TimesheetRow(
            UUID userId,
            // Số ngày có chấm công
            long daysWorked,
            long totalMinutes,
            // Số ngày quên ra ca
            long daysMissingCheckOut,
            long shiftsAssigned,
            // Số ngày đi muộn
            long daysLate,
            // Số ngày về sớm
            long daysEarlyLeave,
            // Số ngày có ca nhưng không chấm công
            long daysAbsent
    ) {
    }

    // Một ngày có ca mà không chấm công
    public record Absence(
            UUID userId,
            LocalDate date,
            LocalTime shiftStart,
            LocalTime shiftEnd
    ) {
    }

    public record Timesheet(LocalDate from, LocalDate to, List<TimesheetRow> rows) {
    }
}
