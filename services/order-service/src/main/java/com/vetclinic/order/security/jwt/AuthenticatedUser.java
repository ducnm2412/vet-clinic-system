package com.vetclinic.order.security.jwt;

import org.springframework.security.core.AuthenticatedPrincipal;

import java.util.UUID;

// getName trả về email để thống nhất với auth-service
public record AuthenticatedUser(UUID userId, String email) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return email;
    }
}
