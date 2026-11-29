package com.vetclinic.product.exception;

// Lỗi trùng tên thuốc trong danh mục
public class DuplicateMedicationException extends RuntimeException {

    public DuplicateMedicationException(String message) {
        super(message);
    }
}
