package com.vetclinic.auth.service;

import com.vetclinic.auth.domain.RefreshToken;
import com.vetclinic.auth.exception.InvalidRefreshTokenException;
import com.vetclinic.auth.repository.RefreshTokenRepository;
import com.vetclinic.auth.security.TokenHasher;
import com.vetclinic.auth.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

// Quản lý vòng đời refresh token: sinh ngẫu nhiên, lưu bản băm, xoay vòng mỗi lần dùng
// Token cũ bị dùng lại thì thu hồi mọi phiên
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    // Tạo refresh token mới và trả về chuỗi gốc
    @Transactional
    public String issue(UUID userId) {
        String raw = TokenHasher.newRawToken();

        refreshTokenRepository.save(RefreshToken.builder()
                .userId(userId)
                .tokenHash(TokenHasher.hash(raw))
                .expiresAt(Instant.now().plus(Duration.ofMillis(jwtProperties.getRefreshTokenExpiration())))
                .build());

        return raw;
    }

    // Kiểm tra và thu hồi refresh token, trả về chủ sở hữu
    // Không rollback khi lỗi để giữ lệnh thu hồi
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public UUID consume(String raw) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(TokenHasher.hash(raw))
                .orElseThrow(InvalidRefreshTokenException::new);

        Instant now = Instant.now();

        if (token.isRevoked()) {
            // Token đã xoay vòng bị dùng lại, thu hồi mọi phiên của tài khoản
            refreshTokenRepository.revokeAllActiveForUser(token.getUserId(), now);
            throw new InvalidRefreshTokenException();
        }

        if (token.isExpired(now)) {
            throw new InvalidRefreshTokenException();
        }

        token.setRevokedAt(now);
        return token.getUserId();
    }

    // Đăng xuất, token không tồn tại hoặc đã thu hồi thì bỏ qua
    @Transactional
    public void revoke(String raw) {
        refreshTokenRepository.findByTokenHash(TokenHasher.hash(raw))
                .filter(t -> !t.isRevoked())
                .ifPresent(t -> t.setRevokedAt(Instant.now()));
    }
}
