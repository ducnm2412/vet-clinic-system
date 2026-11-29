package com.vetclinic.auth.exception;

// Từ chối khoá tài khoản vì hệ thống sẽ mất quyền quản trị (409)
public class AccountStatusChangeException extends RuntimeException {

    public AccountStatusChangeException(String message) {
        super(message);
    }
}
