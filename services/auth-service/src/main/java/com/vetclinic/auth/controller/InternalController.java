package com.vetclinic.auth.controller;

import com.vetclinic.auth.domain.RoleName;
import com.vetclinic.auth.domain.UserStatus;
import com.vetclinic.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// API nội bộ giữa các service, chỉ vào được bằng khoá nội bộ
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalController {

    private final UserRepository userRepository;

    // Lấy id các tài khoản đang hoạt động theo vai trò để gửi thông báo
    @GetMapping("/users/ids")
    public List<UUID> userIdsByRole(@RequestParam RoleName role) {
        return userRepository.findIdsByRoleAndStatus(role, UserStatus.ACTIVE);
    }

    // Lấy họ tên theo danh sách id, id không tồn tại thì bỏ qua
    @GetMapping("/users/names")
    public Map<UUID, String> userNames(@RequestParam List<UUID> ids) {
        Map<UUID, String> names = new LinkedHashMap<>();
        userRepository.findAllById(ids).forEach(user -> names.put(user.getId(),
                ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                        + (user.getLastName() == null ? "" : user.getLastName())).trim()));
        return names;
    }
}
