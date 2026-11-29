package com.vetclinic.order.domain;

/** Hoàn tiền cho đơn đã trả online mà bị huỷ. NULL nghĩa là đơn không cần hoàn. */
public enum RefundStatus {

    /** Chờ job gọi cổng thanh toán hoàn tiền tự động. */
    PENDING,

    /** Đã hoàn xong — tự động qua cổng, hoặc quản trị viên ghi nhận đã hoàn tay. */
    REFUNDED,

    /** Cổng từ chối hoặc gọi lỗi nhiều lần: quản trị viên hoàn tay rồi ghi nhận, hoặc cho thử lại. */
    FAILED,

    /** Cổng đang dùng không hoàn tự động được (giả lập, QR) hoặc hoàn tự động đang tắt: hoàn tay. */
    MANUAL_REQUIRED
}
