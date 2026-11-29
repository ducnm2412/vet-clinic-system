package com.vetclinic.auth.service;

import com.vetclinic.auth.domain.RoleName;
import com.vetclinic.auth.domain.User;
import com.vetclinic.auth.domain.UserStatus;
import com.vetclinic.auth.dto.AuthResponse;
import com.vetclinic.auth.dto.CreateStaffAccountRequest;
import com.vetclinic.auth.dto.LoginRequest;
import com.vetclinic.auth.exception.InvalidRefreshTokenException;
import com.vetclinic.auth.repository.RefreshTokenRepository;
import com.vetclinic.auth.repository.UserRepository;
import com.vetclinic.auth.security.jwt.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Test làm mới phiên đăng nhập, mỗi test kiểm tra một tính chất an toàn
@SpringBootTest(properties = "eureka.client.enabled=false")
@Transactional
class RefreshTokenTest {

    private static final String PASSWORD = "password123";

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private JwtUtil jwtUtil;

    private AuthResponse loginAs(String email) {
        authService.createStaffAccount(new CreateStaffAccountRequest("Refresh", "Tester", email, PASSWORD, RoleName.STAFF));
        return authService.login(new LoginRequest(email, PASSWORD));
    }

    @Test
    void refresh_returnsNewUsablePair() {
        AuthResponse first = loginAs("rt-basic@example.com");

        AuthResponse second = authService.refresh(first.refreshToken());

        assertThat(second.accessToken()).isNotBlank();
        assertThat(second.refreshToken()).isNotBlank().isNotEqualTo(first.refreshToken());
        // Access token mới phải có đủ danh tính và vai trò
        var claims = jwtUtil.parseClaims(second.accessToken());
        assertThat(claims.getSubject()).isEqualTo("rt-basic@example.com");
        assertThat(jwtUtil.extractRoles(claims)).containsExactly("STAFF");
    }

    @Test
    void refresh_rotates_oldTokenStopsWorking() {
        AuthResponse first = loginAs("rt-rotate@example.com");
        authService.refresh(first.refreshToken());

        assertThatThrownBy(() -> authService.refresh(first.refreshToken()))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refreshToken_isNotAJwt_soItCannotBeUsedAsAccessToken() {
        AuthResponse res = loginAs("rt-opaque@example.com");

        // Refresh token là chuỗi ngẫu nhiên, không phải JWT
        assertThat(res.refreshToken()).doesNotContain(".");
        assertThat(jwtUtil.isTokenValid(res.refreshToken())).isFalse();
    }

    @Test
    void refreshToken_isStoredHashed_neverInPlainText() {
        AuthResponse res = loginAs("rt-hash@example.com");

        // Database chỉ lưu bản băm, không lưu token gốc
        assertThat(refreshTokenRepository.findAll())
                .extracting(t -> t.getTokenHash())
                .doesNotContain(res.refreshToken())
                .allSatisfy(hash -> assertThat(hash).hasSize(64));
    }

    @Test
    void refresh_unknownToken_throws() {
        assertThatThrownBy(() -> authService.refresh("khong-ton-tai"))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refresh_expiredToken_throws() {
        AuthResponse res = loginAs("rt-expired@example.com");
        refreshTokenRepository.findAll().forEach(t -> t.setExpiresAt(Instant.now().minusSeconds(1)));
        refreshTokenRepository.flush();

        assertThatThrownBy(() -> authService.refresh(res.refreshToken()))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refresh_whenUserNoLongerActive_throws() {
        AuthResponse res = loginAs("rt-inactive@example.com");
        User user = userRepository.findByEmail("rt-inactive@example.com").orElseThrow();
        user.setStatus(UserStatus.INACTIVE);
        userRepository.saveAndFlush(user);

        // Tài khoản không còn hoạt động thì không làm mới được dù token còn hạn
        assertThatThrownBy(() -> authService.refresh(res.refreshToken()))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void logout_revokesToken() {
        AuthResponse res = loginAs("rt-logout@example.com");

        authService.logout(res.refreshToken());

        assertThatThrownBy(() -> authService.refresh(res.refreshToken()))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void logout_unknownToken_isSilent() {
        // Đăng xuất bằng token không tồn tại hoặc đã hết hạn không báo lỗi
        authService.logout("khong-ton-tai");
    }

    // Token đã xoay vòng bị dùng lại thì thu hồi mọi phiên
    // Chạy ngoài transaction để kiểm tra lệnh thu hồi đã thật sự commit
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void refresh_reusingRotatedToken_revokesEverySessionOfThatUser() {
        String email = "rt-reuse@example.com";
        try {
            AuthResponse stolen = loginAs(email);
            AuthResponse legit = authService.refresh(stolen.refreshToken());

            assertThatThrownBy(() -> authService.refresh(stolen.refreshToken()))
                    .isInstanceOf(InvalidRefreshTokenException.class);

            // Token mới nhất của người dùng thật cũng bị thu hồi
            assertThatThrownBy(() -> authService.refresh(legit.refreshToken()))
                    .isInstanceOf(InvalidRefreshTokenException.class);
        } finally {
            userRepository.findByEmail(email).ifPresent(userRepository::delete);
        }
    }
}
