package com.vetclinic.reporting.dto;

import com.vetclinic.reporting.client.SourceClients.AppointmentCounts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Dữ liệu báo cáo trả cho frontend, nguồn không trả lời thì field là null
// và tên nguồn nằm trong unavailable
public final class Reports {

    private Reports() {
    }

    public record Revenue(LocalDate from, LocalDate to, Interval interval, List<RevenuePoint> points,
                          RevenueTotals totals, List<String> unavailable) {
    }

    // Doanh thu của một kỳ, kỳ đầu và cuối có thể bị cắt ngắn
    public record RevenuePoint(LocalDate periodStart, LocalDate periodEnd, BigDecimal sales, BigDecimal services,
                               BigDecimal total) {
    }

    public record RevenueTotals(BigDecimal sales, BigDecimal services, BigDecimal total, Long ordersCompleted,
                                Long payments) {
    }

    public record Appointments(LocalDate from, LocalDate to, Interval interval, AppointmentCounts totals,
                               Double cancellationRate, Double noShowRate, List<AppointmentPoint> points,
                               List<DoctorRow> byDoctor) {
    }

    public record AppointmentPoint(LocalDate periodStart, LocalDate periodEnd, AppointmentCounts counts) {
    }

    // Số lịch khám theo bác sĩ, tên có thể null
    public record DoctorRow(UUID doctorUserId, String doctorName, AppointmentCounts counts,
                            Double cancellationRate) {
    }

    public record Summary(LocalDate from, LocalDate to, BigDecimal salesRevenue, BigDecimal serviceRevenue,
                          BigDecimal totalRevenue, OrderTotals orders, AppointmentCounts appointments,
                          Double cancellationRate, List<String> unavailable) {
    }

    public record OrderTotals(long created, long completed, long cancelled) {
    }
}
