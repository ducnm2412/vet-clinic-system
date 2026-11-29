package com.vetclinic.product.domain;

public enum StockMovementType {
    // Nhập kho
    IMPORT,
    // Điều chỉnh sau kiểm kê, có thể âm hoặc dương
    ADJUSTMENT,
    // Trừ kho khi bán
    SALE,
    // Hoàn kho khi đơn bị huỷ
    RETURN
}
