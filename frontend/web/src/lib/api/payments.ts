import { http } from "./client";
import type { Payment, SetAmountRequest, SetItemsRequest } from "@/types";

// API thu tiền tại quầy cho nhân viên và quản trị
export const paymentApi = {
  // Phiếu thu chưa xong
  pending: () => http.get<Payment[]>("/payment/payments/pending"),

  // Nhập số tiền của phiếu thu
  setAmount: (id: string, body: SetAmountRequest) =>
    http.put<Payment>(`/payment/payments/${id}/amount`, body),

  // Chốt tiền theo từng dòng thuốc
  setItems: (id: string, body: SetItemsRequest) =>
    http.put<Payment>(`/payment/payments/${id}/items`, body),

  // Thu tiền mặt trực tiếp, giao diện không còn dùng
  confirmCash: (id: string) => http.put<Payment>(`/payment/payments/${id}/confirm-cash`),
};
