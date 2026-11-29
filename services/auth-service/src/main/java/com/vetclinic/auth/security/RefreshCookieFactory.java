package com.vetclinic.auth.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

// Tạo cookie httpOnly chứa refresh token, SameSite Lax, path theo đường dẫn trình duyệt nhìn thấy
@Component
public class RefreshCookieFactory {

    private static final String COOKIE_NAME = "refreshToken";
    private static final String COOKIE_PATH = "/api/auth";

    private final boolean secure;
    private final Duration maxAge;

    public RefreshCookieFactory(
            @Value("${app.refresh-cookie.secure}") boolean secure,
            @Value("${jwt.refresh-token-expiration}") long maxAgeMs) {
        this.secure = secure;
        this.maxAge = Duration.ofMillis(maxAgeMs);
    }

    public ResponseCookie build(String refreshToken) {
        return base(refreshToken).maxAge(maxAge).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(COOKIE_PATH);
    }
}
