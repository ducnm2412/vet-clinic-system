package com.vetclinic.auth.security.facebook;

// Thông tin cơ bản lấy từ Graph API sau khi xác minh access token
public record FacebookProfile(String id, String email, String firstName, String lastName) {
}
