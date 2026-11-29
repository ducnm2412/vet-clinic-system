package com.vetclinic.notification.security.jwt;

import org.springframework.security.core.AuthenticatedPrincipal;

import java.util.UUID;

// getName trả email để dùng nhất quán như auth-service
public record AuthenticatedUser(UUID userId, String email) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return email;
    }
}
