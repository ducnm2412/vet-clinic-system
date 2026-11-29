package com.vetclinic.product.exception;

import java.util.UUID;

// Lỗi kho không đủ hàng, thông báo nêu tên sản phẩm
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String productName, String unit, int available, int requested) {
        super("Sản phẩm \"" + productName + "\" chỉ còn " + available + " " + unit + ", cần " + requested);
    }

    public InsufficientStockException(UUID productId, int available, int requested) {
        super("Sản phẩm " + productId + " chỉ còn " + available + ", cần " + requested);
    }
}
