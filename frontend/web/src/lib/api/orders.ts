import { http, qs } from "./client";
import { devMock, mockCart, mockOrderDetail, mockOrderHistory, mockOrderPage } from "./mock-account"; // MOCK-TẠM
import type {
  AddToCartRequest,
  Cart,
  CheckoutRequest,
  CounterInvoiceRequest,
  Order,
  OrderStatus,
  OrderStatusHistory,
  MockPaymentSubmit,
  OrderSummary,
  PageResponse,
  PaymentInit,
  PaymentResult,
} from "@/types";

// API giỏ hàng cho khách hàng
export const cartApi = {
  // MOCK-TẠM: dùng giỏ mẫu khi backend lỗi lúc dev
  get: () => devMock(http.get<Cart>("/cart"), mockCart.get),
  addItem: (body: AddToCartRequest) =>
    devMock(http.post<Cart>("/cart/items", body), () => mockCart.add(body.productId, body.quantity)),
  updateItem: (productId: string, quantity: number) =>
    devMock(http.put<Cart>(`/cart/items/${productId}`, { quantity }), () => mockCart.update(productId, quantity)),
  removeItem: (productId: string) =>
    devMock(http.del<Cart>(`/cart/items/${productId}`), () => mockCart.update(productId, 0)),
  clear: () => devMock(http.del<void>("/cart"), mockCart.clear),
};

export const orderApi = {
  checkout: (body: CheckoutRequest) => http.post<Order>("/orders", body),

  // Đơn của chính mình
  mine: (page = 0, size = 20) =>
    devMock(http.get<PageResponse<OrderSummary>>(`/orders${qs({ page, size })}`), () => mockOrderPage(page, size)), // MOCK-TẠM
  byId: (id: string) => devMock(http.get<Order>(`/orders/${id}`), () => mockOrderDetail(id)), // MOCK-TẠM
  history: (id: string) => devMock(http.get<OrderStatusHistory[]>(`/orders/${id}/history`), () => mockOrderHistory(id)), // MOCK-TẠM
  cancelMine: (id: string, reason: string) => http.post<Order>(`/orders/${id}/cancel`, { reason }),
  // Khách xác nhận đã nhận hàng
  confirmReceived: (id: string) => http.post<Order>(`/orders/${id}/received`),

  // Lấy link thanh toán đơn online
  startPayment: (id: string) => http.post<PaymentInit>(`/orders/${id}/pay`),
  // Gửi kết quả từ cổng thanh toán giả lập
  submitMockPayment: (body: MockPaymentSubmit) =>
    http.post<PaymentResult>("/orders/pay/mock/submit", body),
  // Gửi tham số trả về của VNPAY để backend kiểm chữ ký
  vnpayReturn: (params: Record<string, string>) =>
    http.get<PaymentResult>(`/orders/pay/vnpay/return${qs(params)}`),
};

// API quản lý đơn cho nhân viên và quản trị
export const orderManageApi = {
  list: (params: { status?: OrderStatus; assignedTo?: string; page?: number; size?: number } = {}) =>
    http.get<PageResponse<OrderSummary>>(
      `/orders/manage${qs({
        status: params.status,
        assignedTo: params.assignedTo,
        page: params.page ?? 0,
        size: params.size ?? 20,
      })}`,
    ),
  // Nhận phụ trách đơn
  claim: (id: string) => http.post<Order>(`/orders/manage/${id}/claim`),
  byId: (id: string) => http.get<Order>(`/orders/manage/${id}`),

  // Lập và thu hoá đơn tại quầy trong một lần
  createCounterInvoice: (body: CounterInvoiceRequest) =>
    http.post<Order>("/orders/manage/counter", body),

  // Lấy hoặc lập hoá đơn chờ của khoản khám
  openExamInvoice: (paymentId: string) =>
    http.post<Order>(`/orders/manage/exam-invoice/${paymentId}`),

  // Thay danh sách sản phẩm trên hoá đơn chờ thu
  replaceCounterItems: (id: string, items: CounterInvoiceRequest["items"]) =>
    http.put<Order>(`/orders/manage/${id}/items`, { items: items ?? [] }),

  // Thu tiền hoá đơn quầy đang chờ
  collectCounterInvoice: (
    id: string,
    body: {
      paymentMethod: CounterInvoiceRequest["paymentMethod"];
      customerName?: string;
      customerPhone?: string;
      transferReference?: string;
      note?: string;
    },
  ) => http.post<Order>(`/orders/manage/${id}/collect`, body),

  // Xác nhận đơn để trừ kho
  confirm: (id: string) => http.post<Order>(`/orders/manage/${id}/confirm`),
  // Xác nhận đã nhận tiền chuyển khoản QR
  confirmTransferReceived: (id: string) =>
    http.post<PaymentResult>(`/orders/manage/${id}/confirm-payment`),
  ship: (id: string) => http.post<Order>(`/orders/manage/${id}/ship`),
  complete: (id: string) => http.post<Order>(`/orders/manage/${id}/complete`),
  cancel: (id: string, reason: string) =>
    http.post<Order>(`/orders/manage/${id}/cancel`, { reason }),
  // Admin ghi nhận đã hoàn tiền
  markRefunded: (id: string, note: string) =>
    http.post<Order>(`/orders/manage/${id}/refunded`, { note: note.trim() || null }),
  // Admin cho thử hoàn tiền tự động lại sau khi thất bại
  retryRefund: (id: string) => http.post<Order>(`/orders/manage/${id}/refund/retry`),
};

// Các bước tiếp theo hợp lệ của đơn
export function nextActions(status: OrderStatus): Array<"confirm" | "ship" | "complete" | "cancel"> {
  switch (status) {
    case "PENDING":
      return ["confirm", "cancel"];
    case "CONFIRMED":
      return ["ship", "cancel"];
    case "SHIPPING":
      return ["complete", "cancel"];
    default:
      return [];
  }
}
