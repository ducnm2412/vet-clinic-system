package com.vetclinic.auth.service;

import com.vetclinic.auth.domain.User;
import com.vetclinic.auth.domain.UserStatus;
import com.vetclinic.auth.dto.ChangePasswordRequest;
import com.vetclinic.auth.dto.MessageResponse;
import com.vetclinic.auth.exception.AccountLockedException;
import com.vetclinic.auth.exception.InvalidCredentialsException;
import com.vetclinic.auth.exception.PasswordChangeException;
import com.vetclinic.auth.repository.RefreshTokenRepository;
import com.vetclinic.auth.repository.UserRepository;
import com.vetclinic.auth.security.TokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

// Đổi mật khẩu khi đang đăng nhập, bắt buộc nhập đúng mật khẩu hiện tại
// Thu hồi phiên của các thiết bị khác, giữ phiên thiết bị đang dùng
@Service
@RequiredArgsConstructor
public class ChangePasswordService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public MessageResponse change(String email, String currentRefreshToken, ChangePasswordRequest request) {
        User user = userRepository.findByEmail(email).orElseThrow(InvalidCredentialsException::new);

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccountLockedException();
        }

        // Tài khoản Google hoặc Facebook chưa có mật khẩu, phải đặt qua quên mật khẩu
        if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            throw new PasswordChangeException(null,
                    "Tài khoản này đăng nhập bằng Google/Facebook nên chưa có mật khẩu. "
                            + "Hãy dùng \"Quên mật khẩu\" để đặt mật khẩu.");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new PasswordChangeException("currentPassword", "Mật khẩu hiện tại không đúng");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new PasswordChangeException("newPassword", "Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));

        // Không có cookie thì thu hồi toàn bộ phiên
        String keepHash = currentRefreshToken == null ? "" : TokenHasher.hash(currentRefreshToken);
        refreshTokenRepository.revokeAllActiveForUserExcept(user.getId(), Instant.now(), keepHash);

        return new MessageResponse("Đã đổi mật khẩu.");
    }
}
