package com.vetclinic.auth.exception;

// Refresh token không dùng được, gộp mọi lý do vào một thông báo để tránh bị dò
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Refresh token is invalid or has expired");
    }
}
