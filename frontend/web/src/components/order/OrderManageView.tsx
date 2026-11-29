"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ApiError, nextActions, orderManageApi } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { ORDER_PAYMENT_METHOD, ORDER_PAYMENT_STATUS, ORDER_STATUS } from "@/lib/utils/status";
import { formatDateTime, formatPrice } from "@/lib/utils/format";
import type { OrderStatus, OrderSummary } from "@/types";
import {
  Button,
  DataTable,
  Dialog,
  EmptyState,
  ErrorState,
  Pagination,
  Spinner,
  StatusTag,
  Tag,
  TableFrame,
  TableSkeleton,
  TextAreaField,
  useToast,
  type Column,
} from "@/components/ui";

const TABS: Array<{ value: OrderStatus | "ALL"; label: string }> = [
  { value: "ALL", label: "Tất cả" },
  { value: "PENDING", label: "Chờ xác nhận" },
  { value: "CONFIRMED", label: "Đã xác nhận" },
  { value: "SHIPPING", label: "Đang giao" },
  { value: "COMPLETED", label: "Hoàn tất" },
  { value: "CANCELLED", label: "Đã huỷ" },
];

const ACTION_LABEL = {
  confirm: "Xác nhận",
  ship: "Giao hàng",
  complete: "Hoàn tất",
  cancel: "Huỷ đơn",
} as const;

/** Quản lý đơn cho nhân viên và quản trị — hai vai trò dùng chung endpoint `/orders/manage`. */
export function OrderManageView() {
  const { userId } = useAuth();
  const [status, setStatus] = useState<OrderStatus | "ALL">("PENDING");
  // "Đơn của tôi": chỉ đơn hệ thống đã chia (hoặc mình đã nhận) cho người đang đăng nhập.
  const [mine, setMine] = useState(false);
  const [page, setPage] = useState(0);
  const [openId, setOpenId] = useState<string | null>(null);

  const assignedTo = mine && userId ? userId : undefined;
  const orders = useQuery({
    queryKey: ["orders", "manage", { status, assignedTo, page }],
    queryFn: () =>
      orderManageApi.list({ status: status === "ALL" ? undefined : status, assignedTo, page, size: 20 }),
  });

  const columns: Column<OrderSummary>[] = [
    {
      key: "code",
      header: "Mã đơn",
      cell: (o) => (
        <span className="inline-flex flex-wrap items-center gap-2">
          <span className="font-medium text-ink">{o.orderCode}</span>
          {o.channel === "COUNTER" && <Tag>Tại quầy</Tag>}
          {o.paymentMethod === "ONLINE" && <Tag>Online</Tag>}
          {o.refundRequired && <Tag className="border-danger text-danger">Cần hoàn tiền</Tag>}
        </span>
      ),
    },
    { key: "recipient", header: "Người nhận", cell: (o) => o.recipientName },
    {
      key: "assignee",
      header: "Phụ trách",
      hideBelow: "md",
      cell: (o) =>
        o.channel === "COUNTER" ? (
          <span className="text-bark">—</span>
        ) : o.assignedStaffId === null ? (
          <span className="text-bark">Chưa giao</span>
        ) : o.assignedStaffId === userId ? (
          <Tag className="border-moss/50 text-moss">Của bạn</Tag>
        ) : (
          <span className="text-ink-soft">{o.assignedStaffName ?? "Nhân viên khác"}</span>
        ),
    },
    {
      key: "created",
      header: "Đặt lúc",
      hideBelow: "lg",
      cell: (o) => <span className="text-bark">{formatDateTime(o.createdAt)}</span>,
    },
    { key: "items", header: "Số món", numeric: true, hideBelow: "lg", cell: (o) => o.totalItems },
    { key: "status", header: "Trạng thái", cell: (o) => <StatusTag status={ORDER_STATUS[o.status]} /> },
    {
      key: "payment",
      header: "Thanh toán",
      hideBelow: "md",
      cell: (o) => <StatusTag status={ORDER_PAYMENT_STATUS[o.paymentStatus]} />,
    },
    { key: "total", header: "Tổng tiền", numeric: true, cell: (o) => formatPrice(o.total) },
  ];

  return (
    <>
      <div className="mb-2 flex flex-wrap gap-1.5" role="group" aria-label="Lọc theo người phụ trách">
        {[
          { value: false, label: "Tất cả đơn" },
          { value: true, label: "Đơn của tôi" },
        ].map((t) => (
          <button
            key={t.label}
            onClick={() => {
              setMine(t.value);
              setPage(0);
            }}
            aria-pressed={mine === t.value}
            className={`rounded-[var(--radius-control)] border px-3 py-1.5 text-sm transition-colors ${
              mine === t.value
                ? "border-moss bg-moss-wash font-medium text-ink"
                : "border-line-strong bg-surface text-ink-soft hover:bg-paper"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      <div className="mb-3 flex flex-wrap gap-1.5" role="group" aria-label="Lọc theo trạng thái đơn">
        {TABS.map((t) => (
          <button
            key={t.value}
            onClick={() => {
              setStatus(t.value);
              setPage(0);
            }}
            aria-pressed={status === t.value}
            className={`rounded-[var(--radius-control)] border px-3 py-1.5 text-sm transition-colors ${
              status === t.value
                ? "border-moss bg-moss-wash font-medium text-ink"
                : "border-line-strong bg-surface text-ink-soft hover:bg-paper"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      <TableFrame title="Đơn hàng">
        {orders.isLoading ? (
          <TableSkeleton rows={6} cols={5} />
        ) : orders.isError ? (
          <div className="p-4">
            <ErrorState
              message={
                orders.error instanceof ApiError ? orders.error.message : "Không tải được đơn hàng."
              }
              onRetry={() => orders.refetch()}
            />
          </div>
        ) : (
          <>
            <DataTable
              caption="Danh sách đơn hàng"
              rows={orders.data?.content ?? []}
              keyOf={(o) => o.id}
              columns={columns}
              onRowClick={(o) => setOpenId(o.id)}
              empty={
                <EmptyState
                  title={
                    mine
                      ? "Chưa có đơn nào được giao cho bạn"
                      : status === "ALL"
                        ? "Chưa có đơn hàng nào"
                        : "Không có đơn nào ở trạng thái này"
                  }
                />
              }
            />
            {orders.data && (
              <Pagination
                page={orders.data.page}
                totalPages={orders.data.totalPages}
                totalElements={orders.data.totalElements}
                unitLabel="đơn hàng"
                onChange={setPage}
              />
            )}
          </>
        )}
      </TableFrame>

      <OrderDetailDialog orderId={openId} onClose={() => setOpenId(null)} />
    </>
  );
}

function OrderDetailDialog({ orderId, onClose }: { orderId: string | null; onClose: () => void }) {
  const qc = useQueryClient();
  const toast = useToast();
  const { userId, hasRole } = useAuth();
  const router = useRouter();
  const [cancelling, setCancelling] = useState(false);
  const [refundNote, setRefundNote] = useState("");
  const [reason, setReason] = useState("");

  const order = useQuery({
    queryKey: ["orders", "manage", orderId],
    queryFn: () => orderManageApi.byId(orderId!),
    enabled: orderId !== null,
  });

  const act = useMutation({
    mutationFn: async (action: keyof typeof ACTION_LABEL) => {
      if (!orderId) throw new Error("Chưa chọn đơn");
      if (action === "cancel") return orderManageApi.cancel(orderId, reason);
      return orderManageApi[action](orderId);
    },
    onSuccess: (_data, action) => {
      qc.invalidateQueries({ queryKey: ["orders"] });
      // Xác nhận đơn phát order.completed để trừ kho; huỷ đơn đã xác nhận thì hoàn kho.
      // Làm mới cả tồn kho để con số trên màn hình kho khớp ngay.
      qc.invalidateQueries({ queryKey: ["products"] });
      toast.success(
        action === "confirm"
          ? "Đã xác nhận đơn, kho đã trừ hàng"
          : action === "cancel"
            ? "Đã huỷ đơn"
            : action === "ship"
              ? "Đã chuyển sang đang giao"
              : "Đã hoàn tất đơn",
      );
      setCancelling(false);
      setReason("");
      onClose();
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Không thực hiện được thao tác."),
  });

  // Quản trị viên đã hoàn tiền ngoài hệ thống (trên cổng VNPAY hoặc chuyển khoản) thì ghi nhận lại.
  const markRefunded = useMutation({
    mutationFn: () => {
      if (!orderId) throw new Error("Chưa chọn đơn");
      return orderManageApi.markRefunded(orderId, refundNote);
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["orders"] });
      toast.success("Đã ghi nhận hoàn tiền cho đơn này");
      setRefundNote("");
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Không ghi nhận được hoàn tiền."),
  });

  const retryRefund = useMutation({
    mutationFn: () => {
      if (!orderId) throw new Error("Chưa chọn đơn");
      return orderManageApi.retryRefund(orderId);
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["orders"] });
      toast.success("Đã cho hoàn tiền tự động thử lại, kết quả có sau khoảng một phút");
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Không thử lại được."),
  });

  // Nhận phụ trách khi người được chia đang bận hoặc đơn chưa chia cho ai; không đổi trạng thái đơn.
  const claim = useMutation({
    mutationFn: () => {
      if (!orderId) throw new Error("Chưa chọn đơn");
      return orderManageApi.claim(orderId);
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["orders"] });
      toast.success("Bạn đã nhận xử lý đơn này");
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Không nhận được đơn."),
  });

  // Chỉ dùng khi hệ thống bật cổng chuyển khoản QR; cổng khác thì backend từ chối và toast báo lý do.
  const confirmTransfer = useMutation({
    mutationFn: () => {
      if (!orderId) throw new Error("Chưa chọn đơn");
      return orderManageApi.confirmTransferReceived(orderId);
    },
    onSuccess: (result) => {
      qc.invalidateQueries({ queryKey: ["orders"] });
      if (result.outcome === "PAID") {
        toast.success("Đã ghi nhận khách chuyển khoản. Bạn có thể xác nhận đơn.");
      } else if (result.outcome === "ALREADY_PAID") {
        toast.success("Đơn này đã được ghi nhận thanh toán trước đó.");
      } else {
        toast.error("Không ghi nhận được thanh toán cho đơn này.");
      }
    },
    onError: (err) =>
      toast.error(err instanceof ApiError ? err.message : "Không ghi nhận được thanh toán."),
  });

  const data = order.data;
  // Đơn online chưa trả thì chưa xác nhận được (backend cũng chặn); ẩn nút để khỏi bấm rồi nhận lỗi.
  const awaitingPayment =
    data !== undefined &&
    data.status === "PENDING" &&
    data.paymentMethod === "ONLINE" &&
    data.paymentStatus === "UNPAID";
  const unpaidCounter =
    data !== undefined && data.channel === "COUNTER" && data.paymentStatus === "UNPAID";
  const actions = data
    ? nextActions(data.status).filter((a) => {
        if (awaitingPayment && a === "confirm") return false;
        // Hoá đơn quầy chờ thu không đi bước xác nhận/giao của đơn online; nhân viên chỉ huỷ được.
        if (unpaidCounter && a !== "cancel") return false;
        return true;
      })
    : [];

  return (
    <Dialog
      open={orderId !== null}
      onClose={onClose}
      title={data ? data.orderCode : "Chi tiết đơn"}
      description={data ? `Đặt lúc ${formatDateTime(data.createdAt)}` : undefined}
      footer={
        data && actions.length > 0 ? (
          <>
            {unpaidCounter && data.examPaymentId && (
              <Button onClick={() => router.push(`/staff/counter?payment=${data.examPaymentId}`)}>
                Mở hoá đơn để thu
              </Button>
            )}
            {awaitingPayment && (
              <Button loading={confirmTransfer.isPending} onClick={() => confirmTransfer.mutate()}>
                Đã nhận tiền
              </Button>
            )}
            {actions
              .filter((a) => a !== "cancel")
              .map((a) => (
                <Button key={a} loading={act.isPending} onClick={() => act.mutate(a)}>
                  {ACTION_LABEL[a]}
                </Button>
              ))}
            {actions.includes("cancel") && (
              <Button variant="danger" onClick={() => setCancelling(true)}>
                Huỷ đơn
              </Button>
            )}
          </>
        ) : (
          <Button variant="secondary" onClick={onClose}>
            Đóng
          </Button>
        )
      }
    >
      {order.isLoading ? (
        <Spinner />
      ) : order.isError || !data ? (
        <ErrorState message="Không tải được chi tiết đơn." onRetry={() => order.refetch()} />
      ) : (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-3">
            <StatusTag status={ORDER_STATUS[data.status]} />
            <StatusTag status={ORDER_PAYMENT_STATUS[data.paymentStatus]} />
            {data.channel === "COUNTER" && <Tag>Tại quầy</Tag>}
            <span className="text-sm text-bark">
              {data.paymentMethod ? ORDER_PAYMENT_METHOD[data.paymentMethod] : "Chưa có cách thu"}
            </span>
          </div>

          {data.channel !== "COUNTER" && data.status !== "COMPLETED" && data.status !== "CANCELLED" && (
            <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
              <span className="text-bark">Phụ trách:</span>
              {data.assignedStaffId === null ? (
                <span className="text-ink">Chưa giao cho ai</span>
              ) : data.assignedStaffId === userId ? (
                <Tag className="border-moss/50 text-moss">Bạn</Tag>
              ) : (
                <span className="font-medium text-ink">{data.assignedStaffName ?? "Nhân viên khác"}</span>
              )}
              {data.assignedStaffId !== userId && (
                <Button size="sm" variant="secondary" loading={claim.isPending} onClick={() => claim.mutate()}>
                  Nhận xử lý
                </Button>
              )}
            </div>
          )}

          {awaitingPayment && (
            <p className="rounded-[var(--radius-control)] bg-amber-wash px-3 py-2 text-sm">
              Khách chọn thanh toán online và chưa trả
              {data.paymentExpiresAt ? ` (hạn ${formatDateTime(data.paymentExpiresAt)})` : ""}. Chưa xác nhận
              được đơn này; quá hạn hệ thống tự huỷ.
            </p>
          )}

          {unpaidCounter && (
            <p className="rounded-[var(--radius-control)] bg-amber-wash px-3 py-2 text-sm">
              Hoá đơn tại quầy đang chờ thu. Không xác nhận hay giao hàng; bấm Mở hoá đơn để thu để thêm
              sản phẩm và thu tiền, hoặc huỷ nếu khách không lấy.
            </p>
          )}

          {data.refundRequired && data.refundStatus === "PENDING" && (
            <p className="rounded-[var(--radius-control)] bg-amber-wash px-3 py-2 text-sm">
              Đơn đã thanh toán online nhưng bị huỷ — hệ thống đang hoàn tiền tự động qua cổng thanh toán
              {data.paidAt ? ` (đã thu lúc ${formatDateTime(data.paidAt)})` : ""}. Không hoàn được thì đơn sẽ
              chuyển sang chờ hoàn tay.
            </p>
          )}

          {data.refundRequired && data.refundStatus !== "PENDING" && (
            <p className="rounded-[var(--radius-control)] bg-danger-wash px-3 py-2 text-sm">
              Đơn đã thanh toán online nhưng bị huỷ — cần hoàn tiền thủ công cho khách
              {data.paidAt ? ` (đã thu lúc ${formatDateTime(data.paidAt)})` : ""}.
              {data.refundStatus === "FAILED" || data.refundStatus === "MANUAL_REQUIRED" ? (
                <span className="mt-1 block text-bark">
                  Hoàn tự động không thực hiện được{data.refundNote ? `: ${data.refundNote}` : ""}.
                </span>
              ) : null}
            </p>
          )}

          {data.refundRequired && data.refundStatus !== "PENDING" && hasRole("ADMIN") && (
            <div className="flex flex-wrap items-center gap-2">
              <input
                value={refundNote}
                onChange={(e) => setRefundNote(e.target.value)}
                maxLength={500}
                placeholder="Ghi chú (mã giao dịch hoàn tiền…)"
                aria-label="Ghi chú hoàn tiền"
                className="min-w-0 flex-1 rounded-[var(--radius-control)] border border-line bg-white px-3 py-1.5 text-sm"
              />
              <Button size="sm" loading={markRefunded.isPending} onClick={() => markRefunded.mutate()}>
                Đã hoàn tiền
              </Button>
              {(data.refundStatus === "FAILED" || data.refundStatus === "MANUAL_REQUIRED") && (
                <Button
                  size="sm"
                  variant="secondary"
                  loading={retryRefund.isPending}
                  onClick={() => retryRefund.mutate()}
                >
                  Thử hoàn tự động lại
                </Button>
              )}
            </div>
          )}

          {data.refundedAt && (
            <p className="rounded-[var(--radius-control)] bg-paper px-3 py-2 text-sm text-bark">
              Đã hoàn tiền cho khách lúc {formatDateTime(data.refundedAt)}
              {data.refundNote ? ` · ${data.refundNote}` : ""}
            </p>
          )}

          {data.paidAt && (
            <p className="text-sm text-bark">
              Đã thu lúc {formatDateTime(data.paidAt)}
              {data.transferReference ? ` · mã giao dịch ${data.transferReference}` : ""}
            </p>
          )}

          <div className="rounded-[var(--radius-control)] bg-paper px-3 py-2.5 text-sm">
            <p className="font-medium text-ink">{data.recipientName}</p>
            {data.recipientPhone && <p className="text-ink-soft">{data.recipientPhone}</p>}
            <p className="mt-0.5 text-ink-soft">{data.shippingAddress}</p>
            {data.userId === null && <p className="mt-0.5 text-bark">Khách lẻ, không có tài khoản</p>}
            {data.note && <p className="mt-1 text-bark">Ghi chú: {data.note}</p>}
          </div>

          <ul className="divide-y divide-line text-sm">
            {data.items.map((it) => (
              <li key={it.productId} className="flex flex-wrap gap-x-3 py-2">
                <span className="min-w-0 flex-1">
                  <span className="block text-ink">{it.productName}</span>
                  <span className="text-xs text-bark">{it.sku}</span>
                </span>
                <span className="tnum text-bark">
                  {formatPrice(it.unitPrice)} × {it.quantity}
                </span>
                <span className="tnum w-24 text-right font-medium">{formatPrice(it.lineTotal)}</span>
              </li>
            ))}
          </ul>

          <dl className="space-y-1 border-t border-line pt-2 text-sm">
            <div className="flex justify-between">
              <dt className="text-bark">Tạm tính</dt>
              <dd className="tnum">{formatPrice(data.subtotal)}</dd>
            </div>
            {data.examAmount > 0 && (
              <div className="flex justify-between">
                <dt className="text-bark">Tiền khám / thuốc</dt>
                <dd className="tnum">{formatPrice(data.examAmount)}</dd>
              </div>
            )}
            {data.channel === "ONLINE" && (
              <div className="flex justify-between">
                <dt className="text-bark">Phí giao hàng</dt>
                <dd className="tnum">{formatPrice(data.shippingFee)}</dd>
              </div>
            )}
            <div className="flex justify-between border-t border-line pt-1 font-medium">
              <dt>Tổng cộng</dt>
              <dd className="tnum">{formatPrice(data.total)}</dd>
            </div>
          </dl>

          {data.status === "CANCELLED" && data.cancelReason && (
            <p className="rounded-[var(--radius-control)] bg-danger-wash px-3 py-2 text-sm">
              Lý do huỷ: {data.cancelReason}
            </p>
          )}

          {cancelling && (
            <div className="rounded-[var(--radius-control)] border border-danger/30 p-3">
              <TextAreaField
                label="Lý do huỷ"
                rows={2}
                required
                hint={
                  data.status === "PENDING"
                    ? "Đơn chưa xác nhận nên kho chưa bị trừ."
                    : "Đơn đã trừ kho — huỷ sẽ hoàn hàng về kho."
                }
                value={reason}
                onChange={(e) => setReason(e.target.value)}
              />
              <div className="mt-3 flex justify-end gap-2">
                <Button variant="secondary" size="sm" onClick={() => setCancelling(false)}>
                  Quay lại
                </Button>
                <Button
                  variant="danger"
                  size="sm"
                  disabled={reason.trim().length === 0}
                  loading={act.isPending}
                  onClick={() => act.mutate("cancel")}
                >
                  Xác nhận huỷ
                </Button>
              </div>
            </div>
          )}
        </div>
      )}
    </Dialog>
  );
}
