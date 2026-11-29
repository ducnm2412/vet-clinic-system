package com.vetclinic.auth.service;

import com.vetclinic.auth.domain.Role;
import com.vetclinic.auth.domain.RoleName;
import com.vetclinic.auth.exception.AccountStatusChangeException;
import com.vetclinic.auth.domain.User;
import com.vetclinic.auth.domain.UserStatus;
import com.vetclinic.auth.dto.AuthResponse;
import com.vetclinic.auth.dto.CreateCustomerAccountRequest;
import com.vetclinic.auth.messaging.CustomerAccountCreatedEvent;
import com.vetclinic.auth.dto.CreateStaffAccountRequest;
import com.vetclinic.auth.dto.LoginRequest;
import com.vetclinic.auth.dto.MessageResponse;
import com.vetclinic.auth.dto.RegisterRequest;
import com.vetclinic.auth.dto.UserResponse;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.vetclinic.auth.exception.AccountLockedException;
import com.vetclinic.auth.exception.EmailAlreadyExistsException;
import com.vetclinic.auth.exception.InvalidCredentialsException;
import com.vetclinic.auth.exception.InvalidGoogleTokenException;
import com.vetclinic.auth.exception.InvalidOrExpiredTokenException;
import com.vetclinic.auth.exception.InvalidRefreshTokenException;
import com.vetclinic.auth.exception.UserNotFoundException;
import com.vetclinic.auth.messaging.UserDeletedEvent;
import com.vetclinic.auth.messaging.StaffAccountCreatedEvent;
import com.vetclinic.auth.messaging.UserRegisteredEvent;
import com.vetclinic.auth.repository.RoleRepository;
import com.vetclinic.auth.repository.UserRepository;
import com.vetclinic.auth.security.facebook.FacebookProfile;
import com.vetclinic.auth.security.facebook.FacebookTokenVerifier;
import com.vetclinic.auth.security.google.GoogleTokenVerifier;
import com.vetclinic.auth.security.jwt.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Duration VERIFICATION_TOKEN_TTL = Duration.ofHours(24);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final RefreshTokenService refreshTokenService;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final FacebookTokenVerifier facebookTokenVerifier;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public MessageResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        Role defaultRole = roleRepository.findByName(RoleName.CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("Default role CUSTOMER not seeded"));

        String verificationToken = generateVerificationToken();

        User user = User.builder()
                .firstName(request.firstName())
                .lastName(request.lastName())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .status(UserStatus.INACTIVE)
                .roles(new HashSet<>(Set.of(defaultRole)))
                .verificationToken(verificationToken)
                .verificationTokenExpiresAt(Instant.now().plus(VERIFICATION_TOKEN_TTL))
                .build();

        userRepository.save(user);

        // Phát sự kiện đăng ký, chỉ gửi lên RabbitMQ sau khi transaction commit
        applicationEventPublisher.publishEvent(new UserRegisteredEvent(user.getId(), user.getEmail(),
                user.getFirstName(), user.getLastName(), verificationToken, user.getVerificationTokenExpiresAt()));

        return new MessageResponse("Registration successful. Please check your email to verify your account.");
    }

    @Transactional
    public MessageResponse createStaffAccount(CreateStaffAccountRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        Role role = roleRepository.findByName(request.role())
                .orElseThrow(() -> new IllegalStateException("Role not seeded: " + request.role()));

        User user = User.builder()
                .firstName(request.firstName())
                .lastName(request.lastName())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .status(UserStatus.ACTIVE)
                .roles(new HashSet<>(Set.of(role)))
                .build();

        userRepository.save(user);

        // Gửi họ tên nhân viên sang profile-service sau khi commit
        applicationEventPublisher.publishEvent(new StaffAccountCreatedEvent(user.getId(), user.getEmail(),
                (user.getFirstName() + " " + user.getLastName()).trim(), request.role().name()));

        return new MessageResponse("Account created for " + request.email() + " with role " + request.role());
    }

    // Lễ tân mở tài khoản cho khách tại quầy, tài khoản hoạt động ngay không cần xác minh email
    @Transactional
    public UserResponse createCustomerAccount(CreateCustomerAccountRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        Role role = roleRepository.findByName(RoleName.CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("Role not seeded: CUSTOMER"));

        User user = User.builder()
                .firstName(request.firstName())
                .lastName(request.lastName())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .status(UserStatus.ACTIVE)
                .roles(new HashSet<>(Set.of(role)))
                .build();

        userRepository.saveAndFlush(user);

        // Gửi số điện thoại sang profile-service để phòng khám liên lạc được với khách
        applicationEventPublisher.publishEvent(new CustomerAccountCreatedEvent(user.getId(), user.getEmail(),
                (user.getFirstName() + " " + user.getLastName()).trim(), request.phone()));

        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getStatus(), extractRoleNames(user), user.getCreatedAt());
    }

    @Transactional
    public MessageResponse deleteUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        // Chỉ cho xoá tài khoản bác sĩ hoặc nhân viên, khách hàng và admin chỉ được khoá
        boolean staffOnly = !user.getRoles().isEmpty() && user.getRoles().stream()
                .allMatch(r -> r.getName() == RoleName.DOCTOR || r.getName() == RoleName.STAFF);
        if (!staffOnly) {
            throw new AccountStatusChangeException(
                    "Only DOCTOR or STAFF accounts can be deleted; lock other accounts instead");
        }

        userRepository.delete(user);
        // Phát sự kiện xoá tài khoản, chỉ gửi lên RabbitMQ sau khi transaction commit
        applicationEventPublisher.publishEvent(new UserDeletedEvent(userId));

        return new MessageResponse("User deleted: " + userId);
    }

    @Transactional
    public MessageResponse verifyEmail(String token) {
        User user = userRepository.findByVerificationToken(token)
                .orElseThrow(InvalidOrExpiredTokenException::new);

        if (user.getVerificationTokenExpiresAt().isBefore(Instant.now())) {
            throw new InvalidOrExpiredTokenException();
        }

        user.setStatus(UserStatus.ACTIVE);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiresAt(null);

        return new MessageResponse("Email verified successfully. You can now log in.");
    }

    // Đăng nhập có ghi refresh token nên cần transaction ghi
    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(InvalidCredentialsException::new);

        // Không có mật khẩu hoặc sai mật khẩu đều trả cùng một lỗi
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccountLockedException();
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidCredentialsException();
        }

        return buildAuthResponse(user);
    }

    // Đăng nhập hoặc đăng ký bằng Google, tìm theo googleSub rồi theo email
    // Không thấy thì tạo tài khoản mới đã kích hoạt
    @Transactional
    public AuthResponse loginWithGoogle(String idToken) {
        GoogleIdToken.Payload payload = googleTokenVerifier.verify(idToken);

        if (!Boolean.TRUE.equals(payload.getEmailVerified())) {
            throw new InvalidGoogleTokenException();
        }

        String googleSub = payload.getSubject();

        User user = userRepository.findByGoogleSub(googleSub)
                .or(() -> userRepository.findByEmail(payload.getEmail()))
                .orElseGet(() -> createGoogleUser(payload));

        if (user.getGoogleSub() == null) {
            user.setGoogleSub(googleSub);
        }

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccountLockedException();
        }
        // Google đã xác minh email nên kích hoạt luôn tài khoản đang chờ xác minh
        if (user.getStatus() == UserStatus.INACTIVE) {
            user.setStatus(UserStatus.ACTIVE);
        }

        return buildAuthResponse(user);
    }

    private User createGoogleUser(GoogleIdToken.Payload payload) {
        Role defaultRole = roleRepository.findByName(RoleName.CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("Default role CUSTOMER not seeded"));

        User user = User.builder()
                .firstName(googleFirstName(payload))
                .lastName(googleLastName(payload))
                .email(payload.getEmail())
                .googleSub(payload.getSubject())
                .status(UserStatus.ACTIVE)
                .roles(new HashSet<>(Set.of(defaultRole)))
                .build();

        return userRepository.save(user);
    }

    private String googleFirstName(GoogleIdToken.Payload payload) {
        String givenName = (String) payload.get("given_name");
        if (givenName != null && !givenName.isBlank()) return givenName;

        String fullName = (String) payload.get("name");
        return fullName != null && !fullName.isBlank() ? fullName : payload.getEmail();
    }

    private String googleLastName(GoogleIdToken.Payload payload) {
        String familyName = (String) payload.get("family_name");
        return familyName != null ? familyName : "";
    }

    // Đăng nhập hoặc đăng ký bằng Facebook, cùng logic với Google
    @Transactional
    public AuthResponse loginWithFacebook(String accessToken) {
        FacebookProfile profile = facebookTokenVerifier.verify(accessToken);

        User user = userRepository.findByFacebookId(profile.id())
                .or(() -> userRepository.findByEmail(profile.email()))
                .orElseGet(() -> createFacebookUser(profile));

        if (user.getFacebookId() == null) {
            user.setFacebookId(profile.id());
        }

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccountLockedException();
        }
        if (user.getStatus() == UserStatus.INACTIVE) {
            user.setStatus(UserStatus.ACTIVE);
        }

        return buildAuthResponse(user);
    }

    private User createFacebookUser(FacebookProfile profile) {
        Role defaultRole = roleRepository.findByName(RoleName.CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("Default role CUSTOMER not seeded"));

        User user = User.builder()
                .firstName(profile.firstName() != null && !profile.firstName().isBlank()
                        ? profile.firstName() : profile.email())
                .lastName(profile.lastName() != null ? profile.lastName() : "")
                .email(profile.email())
                .facebookId(profile.id())
                .status(UserStatus.ACTIVE)
                .roles(new HashSet<>(Set.of(defaultRole)))
                .build();

        return userRepository.save(user);
    }

    // Đổi refresh token lấy cặp token mới, kiểm tra lại trạng thái tài khoản
    // Không rollback khi lỗi để giữ lệnh thu hồi token
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResponse refresh(String refreshToken) {
        UUID userId = refreshTokenService.consume(refreshToken);

        User user = userRepository.findById(userId)
                .orElseThrow(InvalidRefreshTokenException::new);

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidRefreshTokenException();
        }

        return buildAuthResponse(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);

        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getStatus(), extractRoleNames(user), user.getCreatedAt());
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getEmail(), extractRoleNames(user));
        String refreshToken = refreshTokenService.issue(user.getId());

        return new AuthResponse(accessToken, refreshToken);
    }

    private List<String> extractRoleNames(User user) {
        return user.getRoles().stream()
                .map(role -> role.getName().name())
                .toList();
    }

    private String generateVerificationToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
