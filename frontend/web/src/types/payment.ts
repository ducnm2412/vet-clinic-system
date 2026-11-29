// Trạng thái phiếu thu tại quầy
export type PaymentStatus =
  | "PENDING_AMOUNT"
  | "PENDING_PAYMENT"
  | "COMPLETED"
  | "CANCELLED";

export type PaymentMethod = "CASH";

export interface PaymentItem {
  id: string;
  medicationName: string;
  dosage: string;
  frequency: string;
  durationDays: number | null;
  unitPrice: number | null;
  quantity: number | null;
  lineAmount: number | null;
}

export interface Payment {
  id: string;
  medicalRecordId: string;
  appointmentId: string;
  customerUserId: string;
  // Tổng tiền khám cần thu
  amount: number | null;
  // Tên dịch vụ đã đặt
  serviceName: string | null;
  serviceAmount: number | null;
  method: PaymentMethod;
  status: PaymentStatus;
  paidAt: string | null;
  items: PaymentItem[];
  createdAt: string;
  updatedAt: string;
}

// Một dòng thuốc khi chốt phiếu
export interface SetItemsLine {
  itemId: string;
  unitPrice: number;
  quantity: number;
}

export interface SetItemsRequest {
  // Danh sách thuốc, có thể rỗng
  items: SetItemsLine[];
  // Tiền dịch vụ, bỏ trống thì giữ nguyên
  serviceAmount?: number;
  serviceName?: string;
}

export interface SetAmountRequest {
  amount: number;
}
