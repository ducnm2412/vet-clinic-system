package com.vetclinic.auth.service;

import com.vetclinic.auth.domain.PasswordResetToken;
import com.vetclinic.auth.domain.User;
import com.vetclinic.auth.domain.UserStatus;
import com.vetclinic.auth.dto.MessageResponse;
import com.vetclinic.auth.exception.InvalidResetTokenException;
import com.vetclinic.auth.messaging.PasswordResetRequestedEvent;
import com.vetclinic.auth.repository.PasswordResetTokenRepository;
import com.vetclinic.auth.repository.RefreshTokenRepository;
import com.vetclinic.auth.repository.UserRepository;
import com.vetclinic.auth.security.TokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

// Quên mật khẩu: gửi link qua email rồi đặt lại bằng link đó
// Token chỉ lưu bản băm, mỗi lúc chỉ một link có hiệu lực
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final Duration TOKEN_TTL = Duration.ofHours(1);
    // Thời gian chờ giữa hai lần yêu cầu để chống spam email
    private static final Duration REQUEST_COOLDOWN = Duration.ofSeconds(60);

    static final String REQUEST_ACCEPTED_MESSAGE =
            "If that email is registered, we have sent password reset instructions to it.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher applicationEventPublisher;

    // Gửi link đặt lại mật khẩu cho tài khoản đang hoạt động
    // Luôn trả cùng thông báo để không lộ email
    @Transactional
    public MessageResponse requestReset(String email) {
        userRepository.findByEmail(email)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .ifPresent(this::issueToken);

        return new MessageResponse(REQUEST_ACCEPTED_MESSAGE);
    }

    private void issueToken(User user) {
        Instant now = Instant.now();

        if (passwordResetTokenRepository.existsByUserIdAndCreatedAtAfter(user.getId(), now.minus(REQUEST_COOLDOWN))) {
            return;
        }

        passwordResetTokenRepository.invalidateAllActiveForUser(user.getId(), now);

        String raw = TokenHasher.newRawToken();
        Instant expiresAt = now.plus(TOKEN_TTL);
        passwordResetTokenRepository.save(PasswordResetToken.builder()
                .userId(user.getId())
                .tokenHash(TokenHasher.hash(raw))
                .expiresAt(expiresAt)
                .build());

        // Phát sự kiện gửi email, chỉ gửi sau khi transaction commit
        applicationEventPublisher.publishEvent(new PasswordResetRequestedEvent(
                user.getId(), user.getEmail(), user.getFirstName(), raw, expiresAt));
    }

    // Đặt lại mật khẩu bằng link và thu hồi mọi refresh token của người dùng
    @Transactional
    public MessageResponse reset(String rawToken, String newPassword) {
        PasswordResetToken token = passwordResetTokenRepository.findByTokenHash(TokenHasher.hash(rawToken))
                .orElseThrow(InvalidResetTokenException::new);

        Instant now = Instant.now();
        if (token.isUsed() || token.isExpired(now)) {
            throw new InvalidResetTokenException();
        }

        User user = userRepository.findById(token.getUserId())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(InvalidResetTokenException::new);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        token.setUsedAt(now);
        refreshTokenRepository.revokeAllActiveForUser(user.getId(), now);

        return new MessageResponse("Password has been reset. You can now log in with your new password.");
    }
}
