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

/** Giỏ hàng chỉ dành cho CUSTOMER — backend chặn các role khác ở /cart/**. */
export const cartApi = {
  // MOCK-TẠM: khi chạy dev mà backend lỗi thì dùng giỏ mẫu trong bộ nhớ.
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

  /** Đơn của chính mình. */
  mine: (page = 0, size = 20) =>
    devMock(http.get<PageResponse<OrderSummary>>(`/orders${qs({ page, size })}`), () => mockOrderPage(page, size)), // MOCK-TẠM
  byId: (id: string) => devMock(http.get<Order>(`/orders/${id}`), () => mockOrderDetail(id)), // MOCK-TẠM
  history: (id: string) => devMock(http.get<OrderStatusHistory[]>(`/orders/${id}/history`), () => mockOrderHistory(id)), // MOCK-TẠM
  cancelMine: (id: string, reason: string) => http.post<Order>(`/orders/${id}/cancel`, { reason }),
  /** Khách xác nhận đã nhận được hàng (đơn đang giao): đơn chuyển sang hoàn tất. */
  confirmReceived: (id: string) => http.post<Order>(`/orders/${id}/received`),

  /** Lấy link sang cổng để trả tiền đơn online. Mỗi lần gọi cấp link mới và vô hiệu link cũ. */
  startPayment: (id: string) => http.post<PaymentInit>(`/orders/${id}/pay`),
  /** Chỉ dùng ở trang cổng giả lập (chạy thử khi chưa có cổng thật). */
  submitMockPayment: (body: MockPaymentSubmit) =>
    http.post<PaymentResult>("/orders/pay/mock/submit", body),
  /**
   * Trang trả về của VNPAY gửi nguyên các tham số vnp_* (kèm chữ ký) lên đây. Không cần đăng nhập: backend
   * tin chữ ký, không tin người gọi. Gọi lặp lại không gây thêm tác dụng.
   */
  vnpayReturn: (params: Record<string, string>) =>
    http.get<PaymentResult>(`/orders/pay/vnpay/return${qs(params)}`),
};

/** Nhánh quản trị đơn — STAFF/ADMIN. Đặt ở /orders/manage vì gateway đã dành /admin cho auth. */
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
  /** Nhận phụ trách đơn: khi người được chia đang bận hoặc đơn chưa chia cho ai. */
  claim: (id: string) => http.post<Order>(`/orders/manage/${id}/claim`),
  byId: (id: string) => http.get<Order>(`/orders/manage/${id}`),

  /**
   * Hoá đơn gộp tại quầy (tiền khám + sản phẩm), lập và thu trong một lần. Trừ kho ngay và,
   * nếu có khoản khám, hoàn tất khoản đó ở payment-service qua `order.invoice-paid`.
   */
  createCounterInvoice: (body: CounterInvoiceRequest) =>
    http.post<Order>("/orders/manage/counter", body),

  /** Lấy hoá đơn chờ của khoản khám; chưa có (khoản cũ / mất sự kiện) thì lập bù. */
  openExamInvoice: (paymentId: string) =>
    http.post<Order>(`/orders/manage/exam-invoice/${paymentId}`),

  /** Thay danh sách sản phẩm trên hoá đơn quầy đang chờ thu. Chưa trừ kho. */
  replaceCounterItems: (id: string, items: CounterInvoiceRequest["items"]) =>
    http.put<Order>(`/orders/manage/${id}/items`, { items: items ?? [] }),

  /** Thu tiền hoá đơn quầy đang chờ: kiểm lại giá/kho, trừ kho, chốt hoá đơn. */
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

  /**
   * Xác nhận là bước phát `order.completed` để product-service trừ kho.
   * Huỷ đơn đã xác nhận phát `order.cancelled` để hoàn kho.
   */
  confirm: (id: string) => http.post<Order>(`/orders/manage/${id}/confirm`),
  /**
   * Nhân viên xác nhận đã nhận đủ tiền chuyển khoản QR của đơn online. Chỉ dùng được khi hệ thống bật
   * cổng chuyển khoản QR; cổng khác tự báo kết quả về nên backend từ chối.
   */
  confirmTransferReceived: (id: string) =>
    http.post<PaymentResult>(`/orders/manage/${id}/confirm-payment`),
  ship: (id: string) => http.post<Order>(`/orders/manage/${id}/ship`),
  complete: (id: string) => http.post<Order>(`/orders/manage/${id}/complete`),
  cancel: (id: string, reason: string) =>
    http.post<Order>(`/orders/manage/${id}/cancel`, { reason }),
  /** Chỉ ADMIN: ghi nhận đã hoàn tiền (làm ngoài hệ thống) cho đơn online bị huỷ. */
  markRefunded: (id: string, note: string) =>
    http.post<Order>(`/orders/manage/${id}/refunded`, { note: note.trim() || null }),
  /** Chỉ ADMIN: cho hoàn tiền tự động qua cổng thử lại sau khi thất bại. */
  retryRefund: (id: string) => http.post<Order>(`/orders/manage/${id}/refund/retry`),
};

/** Bước hợp lệ tiếp theo. Luật thật nằm ở backend, đây chỉ để biết nút nào nên hiện. */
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
