import type { ReportInterval, ReportSource } from "@/types";

// Màu biểu đồ chép từ token trong globals.css
export const CHART = {
  sales: "#2d4739", // Token moss
  services: "#3a6b8a", // Token info
  completed: "#2d4739", // Token moss
  upcoming: "#c2ccc2", // Token line-strong
  cancelled: "#a33a2e", // Token danger
  noShow: "#b87514", // Token amber
  grid: "#dde3dd", // Token line
  axis: "#6f6455", // Token bark
} as const;

export const SOURCE_LABEL: Record<ReportSource, string> = {
  sales: "doanh thu bán hàng",
  services: "doanh thu khám và đơn thuốc",
  appointments: "số liệu lịch khám",
};

const pad = (n: number) => String(n).padStart(2, "0");

// Ngày dạng yyyy-MM-dd theo giờ máy
export function isoDate(d: Date): string {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function shiftDays(iso: string, days: number): string {
  const [y, m, d] = iso.split("-").map(Number);
  return isoDate(new Date(y, m - 1, d + days));
}

// Số ngày tính cả hai đầu
export function daysBetween(from: string, to: string): number {
  const a = Date.parse(`${from}T00:00:00Z`);
  const b = Date.parse(`${to}T00:00:00Z`);
  return Math.round((b - a) / 86_400_000) + 1;
}

// Nhãn trục của một kỳ
export function periodLabel(interval: ReportInterval, periodStart: string): string {
  const [y, m, d] = periodStart.split("-");
  if (interval === "DAY") return `${d}/${m}`;
  if (interval === "MONTH") return `${m}/${y}`;
  return `Quý ${Math.floor((Number(m) - 1) / 3) + 1}/${y}`;
}

const compact = new Intl.NumberFormat("vi-VN", { notation: "compact", maximumFractionDigits: 1 });

// Rút gọn số lớn cho trục biểu đồ
export function compactNumber(value: number): string {
  return compact.format(value);
}

// Định dạng tỉ lệ phần trăm
export function percent(rate: number | null | undefined): string {
  if (rate === null || rate === undefined) return "—";
  return `${(rate * 100).toLocaleString("vi-VN", { maximumFractionDigits: 1 })}%`;
}
