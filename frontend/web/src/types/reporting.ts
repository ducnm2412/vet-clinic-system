// Kiểu dữ liệu báo cáo, null nghĩa là nguồn không trả lời
export type ReportInterval = "DAY" | "MONTH" | "QUARTER";

// Các nguồn dữ liệu báo cáo
export type ReportSource = "sales" | "services" | "appointments";

export interface RevenuePoint {
  periodStart: string;
  periodEnd: string;
  sales: number | null;
  services: number | null;
  total: number | null;
}

export interface RevenueReport {
  from: string;
  to: string;
  interval: ReportInterval;
  points: RevenuePoint[];
  totals: {
    sales: number | null;
    services: number | null;
    total: number | null;
    ordersCompleted: number | null;
    payments: number | null;
  };
  unavailable: ReportSource[];
}

export interface AppointmentCounts {
  total: number;
  pending: number;
  confirmed: number;
  completed: number;
  cancelled: number;
  noShow: number;
}

export interface AppointmentReport {
  from: string;
  to: string;
  interval: ReportInterval;
  totals: AppointmentCounts;
  // Tỉ lệ huỷ lịch, null khi không có lịch
  cancellationRate: number | null;
  noShowRate: number | null;
  points: { periodStart: string; periodEnd: string; counts: AppointmentCounts }[];
  byDoctor: {
    doctorUserId: string;
    doctorName: string | null;
    counts: AppointmentCounts;
    cancellationRate: number | null;
  }[];
}

export interface ReportSummary {
  from: string;
  to: string;
  salesRevenue: number | null;
  serviceRevenue: number | null;
  totalRevenue: number | null;
  orders: { created: number; completed: number; cancelled: number } | null;
  appointments: AppointmentCounts | null;
  cancellationRate: number | null;
  unavailable: ReportSource[];
}
