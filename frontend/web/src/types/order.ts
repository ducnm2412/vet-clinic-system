export type OrderStatus =
  | "PENDING"
  | "CONFIRMED"
  | "SHIPPING"
  | "COMPLETED"
  | "CANCELLED";

// Các phương thức thanh toán
export type OrderPaymentMethod = "COD" | "ONLINE" | "CASH" | "BANK_TRANSFER";

// Kênh bán: online hoặc tại quầy
export type OrderChannel = "ONLINE" | "COUNTER";

export type OrderPaymentStatus = "UNPAID" | "PAID";

export interface CartItem {
  productId: string;
  sku: string;
  name: string;
  unit: string;
  price: number;
  quantity: number;
  lineTotal: number;
  // Sản phẩm còn mua được hay không
  available: boolean;
  unavailableReason: string | null;
}

export interface Cart {
  items: CartItem[];
  totalItems: number;
  subtotal: number;
  // Giỏ hàng có đặt được hay không
  checkoutable: boolean;
}

export interface OrderItem {
  productId: string;
  sku: string;
  productName: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface OrderSummary {
  id: string;
  orderCode: string;
  status: OrderStatus;
  channel: OrderChannel;
  paymentMethod: OrderPaymentMethod | null;
  paymentStatus: OrderPaymentStatus;
  totalItems: number;
  total: number;
  recipientName: string;
  createdAt: string;
  // Đơn cần hoàn tiền thủ công
  refundRequired: boolean;
  // Nhân viên phụ trách đơn
  assignedStaffId: string | null;
  assignedStaffName: string | null;
}

export type RefundStatus = "PENDING" | "REFUNDED" | "FAILED" | "MANUAL_REQUIRED";

export interface Order {
  id: string;
  orderCode: string;
  // Người mua, null với khách lẻ
  userId: string | null;
  status: OrderStatus;
  channel: OrderChannel;
  // Phương thức thanh toán, có thể null
  paymentMethod: OrderPaymentMethod | null;
  paymentStatus: OrderPaymentStatus;
  recipientName: string;
  recipientPhone: string;
  shippingAddress: string;
  note: string | null;
  subtotal: number;
  shippingFee: number;
  // Khoản khám gộp vào hoá đơn
  examPaymentId: string | null;
  examAmount: number;
  total: number;
  items: OrderItem[];
  createdAt: string;
  confirmedAt: string | null;
  completedAt: string | null;
  paidAt: string | null;
  // Hạn thanh toán của đơn online
  paymentExpiresAt: string | null;
  // Mã giao dịch chuyển khoản
  transferReference: string | null;
  cancelledAt: string | null;
  cancelReason: string | null;
  refundRequired: boolean;
  // Trạng thái hoàn tiền của đơn online bị huỷ
  refundStatus: RefundStatus | null;
  // Thời điểm đã hoàn tiền
  refundedAt: string | null;
  refundNote: string | null;
  assignedStaffId: string | null;
  assignedStaffName: string | null;
}

export interface OrderStatusHistory {
  fromStatus: OrderStatus | null;
  toStatus: OrderStatus;
  changedBy: string | null;
  note: string | null;
  createdAt: string;
}

export interface CheckoutRequest {
  recipientName: string;
  // Số điện thoại 10 chữ số bắt đầu bằng 0
  recipientPhone: string;
  shippingAddress: string;
  note?: string;
  // Chỉ cho chọn COD hoặc ONLINE khi đặt qua giỏ
  paymentMethod: Extract<OrderPaymentMethod, "COD" | "ONLINE">;
}

// Link thanh toán đơn online
export interface PaymentInit {
  orderId: string;
  paymentUrl: string;
  expiresAt: string | null;
}

export type PaymentOutcome =
  | "PAID"
  | "ALREADY_PAID"
  | "FAILED"
  | "UNKNOWN_TRANSACTION"
  | "AMOUNT_MISMATCH";

export interface PaymentResult {
  outcome: PaymentOutcome;
  // Mã đơn, null khi không tìm thấy giao dịch
  orderId: string | null;
  orderCode: string | null;
  paymentStatus: OrderPaymentStatus | null;
}

// Dữ liệu gửi từ trang cổng thanh toán giả lập
export interface MockPaymentSubmit {
  txnRef: string;
  orderCode: string;
  amount: string;
  signature: string;
  outcome: "SUCCESS" | "FAILED" | "CANCELLED";
}

// Một dòng sản phẩm mua thêm tại quầy
export interface CounterInvoiceLine {
  productId: string;
  quantity: number;
}

// Dữ liệu lập và thu hoá đơn tại quầy
export interface CounterInvoiceRequest {
  examPaymentId?: string;
  customerName?: string;
  // Số điện thoại, có thể bỏ trống
  customerPhone?: string;
  items?: CounterInvoiceLine[];
  paymentMethod: Extract<OrderPaymentMethod, "CASH" | "BANK_TRANSFER">;
  // Mã chuyển khoản, chỉ dùng khi chuyển khoản
  transferReference?: string;
  note?: string;
}

export interface AddToCartRequest {
  productId: string;
  quantity: number;
}
