package com.vetclinic.auth.exception;

// Link đặt lại mật khẩu không dùng được, gộp mọi lý do vào một thông báo
public class InvalidResetTokenException extends RuntimeException {

    public InvalidResetTokenException() {
        super("Password reset link is invalid or has expired");
    }
}
