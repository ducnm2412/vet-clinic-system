package com.vetclinic.auth.controller;

import java.util.UUID;
import com.vetclinic.auth.dto.AccessTokenResponse;
import com.vetclinic.auth.dto.AuthResponse;
import com.vetclinic.auth.dto.ChangePasswordRequest;
import com.vetclinic.auth.dto.CreateCustomerAccountRequest;
import com.vetclinic.auth.dto.FacebookLoginRequest;
import com.vetclinic.auth.dto.ForgotPasswordRequest;
import com.vetclinic.auth.dto.GoogleLoginRequest;
import com.vetclinic.auth.dto.LoginRequest;
import com.vetclinic.auth.dto.MessageResponse;
import com.vetclinic.auth.dto.RegisterRequest;
import com.vetclinic.auth.dto.ResetPasswordRequest;
import com.vetclinic.auth.dto.UserResponse;
import com.vetclinic.auth.domain.RoleName;
import com.vetclinic.auth.dto.PageResponse;
import com.vetclinic.auth.exception.InvalidRefreshTokenException;
import com.vetclinic.auth.security.RefreshCookieFactory;
import com.vetclinic.auth.service.UserQueryService;
import com.vetclinic.auth.service.AuthService;
import com.vetclinic.auth.service.ChangePasswordService;
import com.vetclinic.auth.service.PasswordResetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserQueryService userQueryService;
    private final PasswordResetService passwordResetService;
    private final ChangePasswordService changePasswordService;
    private final RefreshCookieFactory refreshCookieFactory;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    // Lễ tân mở tài khoản cho khách vãng lai tại quầy, quyền khai trong SecurityConfig
    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createCustomerAccount(@Valid @RequestBody CreateCustomerAccountRequest request) {
        return authService.createCustomerAccount(request);
    }

    // Lễ tân tìm khách hàng để đặt lịch hộ, chỉ trả tài khoản vai trò CUSTOMER
    @GetMapping("/customers")
    public PageResponse<UserResponse> searchCustomers(@RequestParam(required = false) String keyword,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        return userQueryService.search(RoleName.CUSTOMER, null, keyword, page, size);
    }

    // Lấy họ tên khách theo mã tài khoản để điền vào hoá đơn tại quầy
    @GetMapping("/customers/{userId}")
    public UserResponse getCustomer(@PathVariable UUID userId) {
        return userQueryService.getCustomer(userId);
    }

    @GetMapping("/verify-email")
    public MessageResponse verifyEmail(@RequestParam String token) {
        return authService.verifyEmail(token);
    }

    @PostMapping("/login")
    public ResponseEntity<AccessTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return withRefreshCookie(authService.login(request));
    }

    // Đăng nhập hoặc đăng ký bằng ID token Google lấy từ trình duyệt
    @PostMapping("/google")
    public ResponseEntity<AccessTokenResponse> loginWithGoogle(@Valid @RequestBody GoogleLoginRequest request) {
        return withRefreshCookie(authService.loginWithGoogle(request.idToken()));
    }

    // Đăng nhập hoặc đăng ký bằng access token Facebook lấy từ trình duyệt
    @PostMapping("/facebook")
    public ResponseEntity<AccessTokenResponse> loginWithFacebook(@Valid @RequestBody FacebookLoginRequest request) {
        return withRefreshCookie(authService.loginWithFacebook(request.accessToken()));
    }

    // Làm mới phiên bằng refresh token trong cookie, không cần access token
    @PostMapping("/refresh")
    public ResponseEntity<AccessTokenResponse> refresh(
            @CookieValue(value = "refreshToken", required = false) String refreshToken) {
        if (refreshToken == null) {
            throw new InvalidRefreshTokenException();
        }
        return withRefreshCookie(authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(value = "refreshToken", required = false) String refreshToken) {
        if (refreshToken != null) {
            authService.logout(refreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.clear().toString())
                .build();
    }

    // Luôn trả cùng một thông báo để không lộ email nào có tài khoản
    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return passwordResetService.requestReset(request.email());
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return passwordResetService.reset(request.token(), request.newPassword());
    }

    // Đổi mật khẩu khi đang đăng nhập, giữ phiên thiết bị này và đăng xuất thiết bị khác
    @PostMapping("/change-password")
    public MessageResponse changePassword(
            Authentication authentication,
            @CookieValue(value = "refreshToken", required = false) String refreshToken,
            @Valid @RequestBody ChangePasswordRequest request) {
        return changePasswordService.change(authentication.getName(), refreshToken, request);
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return authService.getCurrentUser(authentication.getName());
    }

    private ResponseEntity<AccessTokenResponse> withRefreshCookie(AuthResponse authResponse) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.build(authResponse.refreshToken()).toString())
                .body(new AccessTokenResponse(authResponse.accessToken()));
    }
}
