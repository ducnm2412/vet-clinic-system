import { http, qs } from "./client";
import type { Medication, MedicationRequest, MedicationStockMovement, StockAdjustmentRequest } from "@/types";

// Số dòng tối đa backend trả mỗi lần
export const MEDICATION_MAX_LIMIT = 50;

// API danh mục và kho thuốc
export const medicationApi = {
  // Tìm thuốc theo tên
  search: (q?: string, opts: { includeInactive?: boolean; limit?: number } = {}) =>
    http.get<Medication[]>(
      `/medications${qs({ q: q?.trim(), includeInactive: opts.includeInactive, limit: opts.limit })}`,
    ),
  create: (body: MedicationRequest) => http.post<Medication>("/medications", body),
  update: (id: string, body: MedicationRequest) => http.put<Medication>(`/medications/${id}`, body),
  // Ẩn thuốc khỏi gợi ý
  hide: (id: string) => http.del<void>(`/medications/${id}`),
  // Hiện lại thuốc, gửi đủ các trường
  unhide: (m: Medication) =>
    http.put<Medication>(`/medications/${m.id}`, {
      name: m.name,
      unit: m.unit ?? undefined,
      caution: m.caution ?? undefined,
      unitPrice: m.unitPrice ?? undefined,
      active: true,
    } satisfies MedicationRequest),

  // Danh sách thuốc kèm tồn cho màn kho
  inventory: (opts: { q?: string; lowOnly?: boolean; includeInactive?: boolean } = {}) =>
    http.get<Medication[]>(
      `/medications/inventory${qs({ q: opts.q?.trim(), lowOnly: opts.lowOnly, includeInactive: opts.includeInactive })}`,
    ),
  adjustStock: (id: string, body: StockAdjustmentRequest) =>
    http.post<Medication>(`/medications/${id}/stock`, body),
  setLowStockThreshold: (id: string, threshold: number) =>
    http.put<Medication>(`/medications/${id}/low-stock-threshold`, { threshold }),
  stockMovements: (id: string) => http.get<MedicationStockMovement[]>(`/medications/${id}/stock-movements`),
};
