package com.vetclinic.order.payment;

import java.io.IOException;

// Gửi yêu cầu JSON tới VNPAY, tách riêng để test thay bằng bản giả
public interface VnpayHttp {

    // Trả về thân phản hồi JSON khi VNPAY trả mã 2xx
    String postJson(String url, String json) throws IOException, InterruptedException;
}
