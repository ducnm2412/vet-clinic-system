package com.vetclinic.auth.service;

import com.vetclinic.auth.domain.RoleName;
import com.vetclinic.auth.domain.User;
import com.vetclinic.auth.domain.UserStatus;
import com.vetclinic.auth.dto.PageResponse;
import com.vetclinic.auth.dto.UserResponse;
import com.vetclinic.auth.exception.UserNotFoundException;
import com.vetclinic.auth.repository.UserRepository;
import jakarta.persistence.criteria.JoinType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

// Truy vấn danh sách tài khoản cho quản trị viên, không trả dữ liệu nhạy cảm
@Service
@RequiredArgsConstructor
public class UserQueryService {

    static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(RoleName role, UserStatus status, String keyword, int page, int size) {
        Specification<User> spec = Specification.where(hasRole(role)).and(hasStatus(status)).and(matches(keyword));
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));

        return PageResponse.of(userRepository.findAll(spec, pageable), UserQueryService::toResponse);
    }

    // Lấy một khách hàng theo id, tài khoản không phải khách hàng coi như không tồn tại
    @Transactional(readOnly = true)
    public UserResponse getCustomer(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        boolean isCustomer = user.getRoles().stream().anyMatch(r -> r.getName() == RoleName.CUSTOMER);
        if (!isCustomer) {
            throw new UserNotFoundException(userId);
        }
        return toResponse(user);
    }

    private static Specification<User> hasRole(RoleName role) {
        if (role == null) {
            return null;
        }
        // Lọc theo vai trò bằng subquery để không bị trùng dòng khi phân trang
        return (root, query, cb) -> {
            var sub = query.subquery(UUID.class);
            var user = sub.from(User.class);
            var roles = user.join("roles", JoinType.INNER);
            sub.select(user.get("id")).where(cb.equal(user.get("id"), root.get("id")), cb.equal(roles.get("name"), role));
            return cb.exists(sub);
        };
    }

    private static Specification<User> hasStatus(UserStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    // Tìm theo email hoặc họ tên, không phân biệt hoa thường
    private static Specification<User> matches(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String pattern = "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> {
            var fullName = cb.lower(cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName")));
            return cb.or(cb.like(cb.lower(root.get("email")), pattern, '\\'), cb.like(fullName, pattern, '\\'));
        };
    }

    // Thoát ký tự % và _ để tìm đúng ký tự đó
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getStatus(), user.getRoles().stream().map(r -> r.getName().name()).sorted().toList(),
                user.getCreatedAt());
    }
}
