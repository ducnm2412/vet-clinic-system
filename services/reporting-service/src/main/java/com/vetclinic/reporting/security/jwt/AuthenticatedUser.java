package com.vetclinic.reporting.security.jwt;

import org.springframework.security.core.AuthenticatedPrincipal;

import java.util.UUID;

// Người dùng đã xác thực, getName() trả về email
public record AuthenticatedUser(UUID userId, String email) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return email;
    }
}
