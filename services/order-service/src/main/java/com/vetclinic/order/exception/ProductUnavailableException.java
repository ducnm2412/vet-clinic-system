package com.vetclinic.order.exception;

// Sản phẩm ngừng bán hoặc không đủ hàng
public class ProductUnavailableException extends RuntimeException {

    public ProductUnavailableException(String message) {
        super(message);
    }
}
