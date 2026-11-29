package com.vetclinic.staff.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

// DTO cho xếp ca trực
public final class Shifts {

    private Shifts() {
    }

    // Yêu cầu xếp ca, cho phép nhiều ngày một lượt
    public record CreateRequest(
            @NotNull UUID userId,
            // Danh sách ngày dạng ISO, Jackson tự đọc
            @NotNull @Size(min = 1, max = 31) List<@NotNull LocalDate> dates,
            // Bỏ trống thì dùng giờ làm việc mặc định của phòng khám
            LocalTime startTime,
            LocalTime endTime,
            @Size(max = 500) String note
    ) {
    }

    public record Response(UUID id, UUID userId, LocalDate date, LocalTime startTime, LocalTime endTime, String note) {
    }

    // Kết quả xếp ca: ngày vừa xếp và ngày đã có ca từ trước
    public record CreateResult(List<Response> created, List<LocalDate> skipped) {
    }
}
