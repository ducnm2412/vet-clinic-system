// Một thuốc trong danh mục

export interface Medication {
  id: string;
  name: string;
  // Đơn vị tính
  unit: string | null;
  // Lưu ý và chống chỉ định
  caution: string | null;
  // Còn hiện trong gợi ý hay không
  active: boolean;
  // Giá bán một đơn vị, có thể null
  unitPrice: number | null;
  // Tồn kho hiện tại
  stockQuantity: number;
  // Ngưỡng báo sắp hết hàng
  lowStockThreshold: number;
}

// Một dòng lịch sử nhập xuất kho thuốc
export interface MedicationStockMovement {
  id: string;
  medicationId: string;
  type: "IMPORT" | "ADJUSTMENT" | "SALE" | "RETURN";
  quantityChange: number;
  quantityAfter: number;
  // Số thuốc thiếu khi trừ kho
  shortfall: number;
  note: string | null;
  // Mã tham chiếu của biến động
  referenceId: string | null;
  createdBy: string | null;
  createdAt: string;
}

export function medicationStockStatusOf(m: Pick<Medication, "stockQuantity" | "lowStockThreshold">):
  "IN_STOCK" | "LOW_STOCK" | "OUT_OF_STOCK" {
  if (m.stockQuantity <= 0) return "OUT_OF_STOCK";
  return m.stockQuantity <= m.lowStockThreshold ? "LOW_STOCK" : "IN_STOCK";
}

export interface MedicationRequest {
  name: string;
  unit?: string;
  caution?: string;
  // Giá bán, để trống là chưa có giá
  unitPrice?: number;
  // Trạng thái hiện, để trống thì giữ nguyên
  active?: boolean;
}

// Một dòng trong danh sách đơn mẫu
export interface PrescriptionTemplateSummary {
  id: string;
  name: string;
  diagnosis: string;
  itemCount: number;
}

// Một thuốc trong đơn mẫu
export interface PrescriptionTemplateLine {
  id: string;
  medicationId: string;
  medicationName: string;
  medicationUnit: string | null;
  medicationCaution: string | null;
  // Thuốc còn trong danh mục hay không
  medicationActive: boolean;
  dosage: string;
  frequency: string;
  durationDays: number | null;
  notes: string | null;
}

export interface PrescriptionTemplate {
  id: string;
  name: string;
  diagnosis: string;
  treatment: string | null;
  notes: string | null;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  items: PrescriptionTemplateLine[];
}

export interface PrescriptionTemplateLineRequest {
  medicationId: string;
  dosage: string;
  frequency: string;
  durationDays?: number;
  notes?: string;
}

export interface PrescriptionTemplateRequest {
  name: string;
  diagnosis: string;
  treatment?: string;
  notes?: string;
  // Danh sách thuốc theo thứ tự hiển thị
  items: PrescriptionTemplateLineRequest[];
}
