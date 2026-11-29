package com.vetclinic.staff.scheduler;

import com.vetclinic.staff.repository.AttendanceRecordRepository;
import com.vetclinic.staff.service.AttendanceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Định kỳ tự đóng các ngày công đã qua mà quên ra ca
@Slf4j
@Component
public class AttendanceAutoCloseJob {

    // Số bản ghi tối đa xử lý mỗi lượt
    static final int BATCH_SIZE = 200;

    private final AttendanceRecordRepository attendanceRepository;
    private final AttendanceService attendanceService;
    private final boolean enabled;

    public AttendanceAutoCloseJob(AttendanceRecordRepository attendanceRepository,
                                  AttendanceService attendanceService,
                                  @Value("${attendance.auto-close-enabled:true}") boolean enabled) {
        this.attendanceRepository = attendanceRepository;
        this.attendanceService = attendanceService;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${attendance.auto-close-scan-interval-ms:3600000}",
            initialDelayString = "${attendance.auto-close-initial-delay-ms:60000}")
    public void run() {
        if (!enabled) {
            return;
        }
        List<UUID> ids = attendanceRepository.findOpenIdsBefore(
                LocalDate.now(AttendanceService.CLINIC_ZONE), PageRequest.ofSize(BATCH_SIZE));
        int closed = 0;
        for (UUID id : ids) {
            try {
                if (attendanceService.autoClose(id)) {
                    closed++;
                }
            } catch (RuntimeException e) {
                // Lỗi một bản ghi không chặn các bản ghi còn lại
                log.error("Không tự đóng được ngày công {}", id, e);
            }
        }
        if (closed > 0) {
            log.info("Đã tự đóng {} ngày công quên ra ca", closed);
        }
    }
}
