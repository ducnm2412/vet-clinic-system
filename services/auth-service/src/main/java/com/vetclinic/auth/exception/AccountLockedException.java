package com.vetclinic.auth.exception;

// Tài khoản bị khoá (403), chỉ ném sau khi mật khẩu đã khớp để không lộ tài khoản
public class AccountLockedException extends RuntimeException {

    public AccountLockedException() {
        super("Account is locked. Please contact the clinic.");
    }
}
