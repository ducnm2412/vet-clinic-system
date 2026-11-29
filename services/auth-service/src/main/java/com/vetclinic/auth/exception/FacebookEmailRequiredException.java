package com.vetclinic.auth.exception;

// Người dùng không cấp quyền email khi đăng nhập Facebook nên không tạo được tài khoản
public class FacebookEmailRequiredException extends RuntimeException {

    public FacebookEmailRequiredException() {
        super("Facebook login requires the email permission");
    }
}
