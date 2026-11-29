package com.vetclinic.auth.exception;

// Lỗi dữ liệu khi đổi mật khẩu, trả 400 kèm tên ô nhập bị lỗi (có thể null)
public class PasswordChangeException extends RuntimeException {

    private final String field;

    public PasswordChangeException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
