package com.vetclinic.profile.security.jwt;

import org.springframework.security.core.AuthenticatedPrincipal;

import java.util.UUID;

// Thông tin người dùng lấy từ JWT, getName trả về email
public record AuthenticatedUser(UUID userId, String email) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return email;
    }
}
