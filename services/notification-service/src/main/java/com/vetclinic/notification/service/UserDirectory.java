package com.vetclinic.notification.service;

import com.vetclinic.notification.client.AuthServiceClient;
import com.vetclinic.notification.client.StaffServiceClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Lấy danh sách người nhận theo vai trò từ auth-service và nhớ tạm vài phút
@Slf4j
@Component
public class UserDirectory {

    private static final Duration TTL = Duration.ofMinutes(2);

    private record Cached(List<UUID> ids, Instant fetchedAt) {
    }

    private final AuthServiceClient authClient;
    private final StaffServiceClient staffClient;
    private final String internalKey;
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    public UserDirectory(AuthServiceClient authClient, StaffServiceClient staffClient,
                         @Value("${app.internal-api-key:}") String internalKey) {
        this.authClient = authClient;
        this.staffClient = staffClient;
        this.internalKey = internalKey;
    }

    public List<UUID> idsByRole(String role) {
        Cached cached = cache.get(role);
        if (cached != null && cached.fetchedAt().plus(TTL).isAfter(Instant.now())) {
            return cached.ids();
        }
        try {
            List<UUID> ids = List.copyOf(authClient.userIdsByRole(role, internalKey));
            cache.put(role, new Cached(ids, Instant.now()));
            return ids;
        } catch (RuntimeException e) {
            if (cached != null) {
                log.warn("auth-service unreachable, using stale {} recipient list: {}", role, e.getMessage());
                return cached.ids();
            }
            throw e;
        }
    }

    // Lấy nhân viên có ca trong ngày, không xác định được thì trả tất cả nhân viên
    public List<UUID> staffOnShiftOrAll(LocalDate date) {
        List<UUID> all = idsByRole("STAFF");
        if (date == null) {
            return all;
        }
        try {
            List<UUID> onShift = staffClient.userIdsOnShift(date.toString(), internalKey);
            List<UUID> working = all.stream().filter(onShift::contains).toList();
            return working.isEmpty() ? all : working;
        } catch (RuntimeException e) {
            log.warn("staff-service unreachable, notifying every staff member instead: {}", e.getMessage());
            return all;
        }
    }
}
