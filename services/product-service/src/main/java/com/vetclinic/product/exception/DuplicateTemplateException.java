package com.vetclinic.product.exception;

// Lỗi trùng tên đơn mẫu
public class DuplicateTemplateException extends RuntimeException {

    public DuplicateTemplateException(String message) {
        super(message);
    }
}
