-- Hoàn tiền tự động qua cổng thanh toán (VNPAY). Không hoàn được thì chuyển cho quản trị viên hoàn tay
-- rồi bấm "Đã hoàn tiền" (cột refunded_at/refunded_by/refund_note có từ V7).
--
-- refund_status:
--   PENDING          chờ job gọi API hoàn tiền của cổng
--   REFUNDED         đã hoàn (tự động, hoặc quản trị viên ghi nhận hoàn tay)
--   FAILED           cổng từ chối hoặc gọi lỗi nhiều lần: quản trị viên hoàn tay hoặc cho thử lại
--   MANUAL_REQUIRED  cổng đang dùng không hỗ trợ hoàn tự động (giả lập, QR) hoặc hoàn tự động đang tắt

-- Mã giao dịch phía cổng của lần trả thành công (vnp_TransactionNo). API hoàn tiền cần mã này.
ALTER TABLE orders ADD COLUMN IF NOT EXISTS gateway_transaction_no VARCHAR(64);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS refund_status VARCHAR(20);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS refund_attempts INTEGER NOT NULL DEFAULT 0;
-- Mã giao dịch hoàn phía cổng, để đối soát.
ALTER TABLE orders ADD COLUMN IF NOT EXISTS refund_reference VARCHAR(100);

-- Đơn cũ: đã ghi nhận hoàn tay thì REFUNDED; còn nợ khách thì để quản trị viên hoàn tay (không tự gọi cổng
-- cho giao dịch cũ thiếu mã giao dịch).
UPDATE orders SET refund_status = 'REFUNDED'
WHERE refund_status IS NULL AND refunded_at IS NOT NULL;
UPDATE orders SET refund_status = 'MANUAL_REQUIRED'
WHERE refund_status IS NULL AND status = 'CANCELLED' AND payment_status = 'PAID';

CREATE INDEX IF NOT EXISTS idx_orders_refund_pending ON orders (updated_at) WHERE refund_status = 'PENDING';
