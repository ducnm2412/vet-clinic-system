package com.vetclinic.booking.service;

import com.vetclinic.booking.domain.BlockedDoctor;
import com.vetclinic.booking.domain.ClinicSchedule;
import com.vetclinic.booking.domain.SlotStatus;
import com.vetclinic.booking.repository.AppointmentSlotRepository;
import com.vetclinic.booking.repository.BlockedDoctorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

// Khoá bác sĩ thì chặn slot trống từ hôm nay, mở khoá thì mở lại và sinh bù slot
// Lịch đã đặt giữ nguyên, chạy lại nhiều lần vẫn cùng kết quả
@Slf4j
@Service
@RequiredArgsConstructor
public class DoctorBlockService {

    private final BlockedDoctorRepository blockedDoctorRepository;
    private final AppointmentSlotRepository appointmentSlotRepository;
    private final SlotService slotService;

    @Transactional
    public void block(UUID doctorUserId) {
        if (!blockedDoctorRepository.existsById(doctorUserId)) {
            blockedDoctorRepository.save(new BlockedDoctor(doctorUserId, Instant.now()));
        }
        int blocked = appointmentSlotRepository.changeFutureSlotStatus(doctorUserId, SlotStatus.AVAILABLE,
                SlotStatus.BLOCKED, LocalDate.now());
        log.info("Chặn bác sĩ {}: {} slot trống bị khoá", doctorUserId, blocked);
    }

    @Transactional
    public void unblock(UUID doctorUserId) {
        blockedDoctorRepository.deleteById(doctorUserId);
        LocalDate today = LocalDate.now();
        int reopened = appointmentSlotRepository.changeFutureSlotStatus(doctorUserId, SlotStatus.BLOCKED,
                SlotStatus.AVAILABLE, today);
        int created = 0;
        for (int i = 0; i < ClinicSchedule.SLOT_GENERATION_HORIZON_DAYS; i++) {
            created += slotService.generateSlots(doctorUserId, today.plusDays(i)).size();
        }
        log.info("Mở chặn bác sĩ {}: mở lại {} slot, sinh bù {} slot", doctorUserId, reopened, created);
    }
}
