package com.vetclinic.order.exception;

// Không gọi được product-service lúc xác nhận đơn, trả 503
public class StockServiceUnavailableException extends RuntimeException {

    public StockServiceUnavailableException(Throwable cause) {
        super("Chưa kiểm tra được tồn kho, thử xác nhận lại sau ít phút", cause);
    }
}
