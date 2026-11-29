package com.vetclinic.chat.intent;

// Các ý định của tin nhắn, ý định có câu soạn sẵn được trả lời ngay không cần Gemini
public enum Intent {
    // Dấu hiệu nguy hiểm cần đi khám ngay
    EMERGENCY(true),
    // Lạc đề, dò system prompt hoặc nội dung vi phạm
    OFF_TOPIC(true),
    // Chỉ chào hỏi
    GREETING(true),
    // Chỉ cảm ơn hoặc kết thúc
    THANKS(true),
    // Hỏi địa chỉ, hotline, Zalo, email
    CONTACT(true),
    // Hỏi giờ mở cửa và đóng cửa
    OPENING_HOURS(true),
    // Hỏi giá dịch vụ, chuyển cho Gemini
    PRICE(false),
    // Hỏi phòng khám có dịch vụ gì, chuyển cho Gemini
    SERVICE_INFO(false),
    // Hỏi hoặc tìm sản phẩm, chuyển cho Gemini
    PRODUCT(false),
    // Đặt, đổi, huỷ lịch hoặc hỏi giờ trống, chuyển cho Gemini
    BOOKING(false),
    // Hỏi chăm sóc sức khoẻ không khẩn cấp, chuyển cho Gemini
    CARE_ADVICE(false),
    // Các câu khác, để Gemini xử lý
    OTHER(false);

    private final boolean cannedReply;

    Intent(boolean cannedReply) {
        this.cannedReply = cannedReply;
    }

    // Cho biết ý định này có câu trả lời soạn sẵn không
    public boolean hasCannedReply() {
        return cannedReply;
    }
}
