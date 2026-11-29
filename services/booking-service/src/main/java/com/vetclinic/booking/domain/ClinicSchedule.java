package com.vetclinic.booking.domain;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

public class ClinicSchedule {

    private ClinicSchedule() {
    }

    // Múi giờ Việt Nam dùng cho mọi so sánh thời gian hiện tại với slot
    public static final ZoneId ZONE_ID = ZoneId.of("Asia/Ho_Chi_Minh");

    public static final List<LocalTime> SLOT_TIMES = List.of(
            LocalTime.of(8, 0), LocalTime.of(8, 30), LocalTime.of(9, 0), LocalTime.of(9, 30),
            LocalTime.of(10, 0), LocalTime.of(10, 30), LocalTime.of(11, 0), LocalTime.of(11, 30),
            LocalTime.of(13, 0), LocalTime.of(13, 30), LocalTime.of(14, 0), LocalTime.of(14, 30),
            LocalTime.of(15, 0), LocalTime.of(15, 30), LocalTime.of(16, 0), LocalTime.of(16, 30)
    );

    public static final int SLOT_DURATION_MINUTES = 30;

    // Số ngày sinh slot trước mỗi lần chạy tự động
    public static final int SLOT_GENERATION_HORIZON_DAYS = 14;

    // Khách được gửi yêu cầu trước tối đa bao nhiêu ngày, tính cả hôm nay
    public static final int REQUEST_HORIZON_DAYS = 30;

    // Số yêu cầu chưa xử lý tối đa của một khách, chặn gửi hàng loạt
    public static final int MAX_OPEN_REQUESTS_PER_CUSTOMER = 3;
}
