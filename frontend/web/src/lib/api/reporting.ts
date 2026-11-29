import { http, qs } from "./client";
import type { AppointmentReport, ReportInterval, ReportSummary, RevenueReport } from "@/types";

export interface ReportRange {
  // Ngày dạng yyyy-MM-dd
  from: string;
  to: string;
}

// API báo cáo cho quản trị
export const reportingApi = {
  summary: (range: ReportRange) => http.get<ReportSummary>(`/reporting/summary${qs({ ...range })}`),

  revenue: (range: ReportRange, interval: ReportInterval) =>
    http.get<RevenueReport>(`/reporting/revenue${qs({ ...range, interval: interval.toLowerCase() })}`),

  appointments: (range: ReportRange, interval: ReportInterval) =>
    http.get<AppointmentReport>(`/reporting/appointments${qs({ ...range, interval: interval.toLowerCase() })}`),
};
