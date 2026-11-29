-- Hoàn tiền thủ công: đơn online đã trả mà bị huỷ thì quản trị viên hoàn tiền ngoài hệ thống (trên cổng
-- VNPAY hoặc chuyển khoản), rồi bấm "Đã hoàn tiền" để ghi nhận. Có refunded_at thì đơn hết "cần hoàn tiền".
ALTER TABLE orders ADD COLUMN IF NOT EXISTS refunded_at TIMESTAMPTZ;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS refunded_by UUID;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS refund_note VARCHAR(500);
