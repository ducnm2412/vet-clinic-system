package com.vetclinic.product.exception;

// Lỗi đơn mẫu chứa thuốc không hợp lệ
public class InvalidTemplateException extends RuntimeException {

    public InvalidTemplateException(String message) {
        super(message);
    }
}
