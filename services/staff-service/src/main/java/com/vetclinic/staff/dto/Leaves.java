package com.vetclinic.staff.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// DTO cho ghi ngày nghỉ
public final class Leaves {

    private Leaves() {
    }

    // Yêu cầu ghi nghỉ cho nhiều ngày một lượt
    public record CreateRequest(
            @NotNull UUID userId,
            @NotNull @Size(min = 1, max = 31) List<@NotNull LocalDate> dates,
            @Size(max = 500) String reason
    ) {
    }

    public record Response(UUID id, UUID userId, LocalDate date, String reason) {
    }

    // Kết quả ghi nghỉ: ngày đã ghi, ngày bỏ qua và số ca bị gỡ
    public record CreateResult(List<Response> created, List<LocalDate> skipped, int removedShifts) {
    }
}
