package com.vetclinic.booking.service;

import com.vetclinic.booking.client.ProfileServiceClient;
import com.vetclinic.booking.domain.ClinicSchedule;
import com.vetclinic.booking.dto.DoctorSummaryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

// Tự sinh slot cho mọi bác sĩ lúc khởi động và mỗi đêm
// Tắt trong test bằng cấu hình để không chèn dữ liệu vào DB test
@Slf4j
@Component
@ConditionalOnProperty(name = "app.scheduling.slot-generation.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class SlotGenerationScheduler {

    private final SlotService slotService;
    private final ProfileServiceClient profileServiceClient;

    // Chạy một lần sau khi khởi động, chờ Eureka sẵn sàng
    @Scheduled(initialDelay = 45_000, fixedDelay = Long.MAX_VALUE)
    public void generateOnStartup() {
        generateSlotsForAllDoctors();
    }

    @Scheduled(cron = "0 0 1 * * *")
    public void generateNightly() {
        generateSlotsForAllDoctors();
    }

    private void generateSlotsForAllDoctors() {
        List<DoctorSummaryResponse> doctors;
        try {
            doctors = profileServiceClient.listDoctors();
        } catch (Exception e) {
            log.warn("Không lấy được danh sách bác sĩ từ profile-service, bỏ qua lượt auto-generate slot này", e);
            return;
        }

        LocalDate today = LocalDate.now();
        int totalCreated = 0;
        for (DoctorSummaryResponse doctor : doctors) {
            for (int i = 0; i < ClinicSchedule.SLOT_GENERATION_HORIZON_DAYS; i++) {
                totalCreated += slotService.generateSlots(doctor.userId(), today.plusDays(i)).size();
            }
        }

        log.info("Auto-generated {} slot mới cho {} bác sĩ, {} ngày tới (idempotent — bỏ qua slot đã có)",
                totalCreated, doctors.size(), ClinicSchedule.SLOT_GENERATION_HORIZON_DAYS);
    }
}
