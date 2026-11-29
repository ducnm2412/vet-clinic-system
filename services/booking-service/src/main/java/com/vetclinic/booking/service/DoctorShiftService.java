package com.vetclinic.booking.service;

import com.vetclinic.booking.domain.DoctorShift;
import com.vetclinic.booking.domain.SlotStatus;
import com.vetclinic.booking.repository.AppointmentSlotRepository;
import com.vetclinic.booking.repository.DoctorShiftRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

// Mở hoặc đóng giờ khám theo ca trực của bác sĩ, nhận trùng sự kiện vẫn an toàn
@Slf4j
@Service
@RequiredArgsConstructor
public class DoctorShiftService {

    private final DoctorShiftRepository doctorShiftRepository;
    private final AppointmentSlotRepository appointmentSlotRepository;
    private final SlotService slotService;

    @Transactional
    public void addShift(UUID doctorUserId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        doctorShiftRepository.findByDoctorUserIdAndDateAndStartTime(doctorUserId, date, startTime)
                .ifPresentOrElse(existing -> existing.setEndTime(endTime),
                        () -> doctorShiftRepository.saveAndFlush(DoctorShift.builder()
                                .doctorUserId(doctorUserId).date(date)
                                .startTime(startTime).endTime(endTime).build()));

        // Ca của ngày đã qua thì chỉ lưu, không mở giờ khám
        int created = date.isBefore(LocalDate.now()) ? 0 : slotService.generateSlots(doctorUserId, date).size();
        log.info("Ca mới của bác sĩ {} ngày {} ({}–{}): mở thêm {} khung giờ",
                doctorUserId, date, startTime, endTime, created);
    }

    @Transactional
    public void removeShift(UUID doctorUserId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        doctorShiftRepository.findByDoctorUserIdAndDateAndStartTime(doctorUserId, date, startTime)
                .ifPresent(doctorShiftRepository::delete);

        // Đóng các slot còn trống trong ca vừa bỏ, slot đã có khách giữ nguyên
        int closed = 0;
        for (var slot : appointmentSlotRepository.findByDoctorUserIdAndDate(doctorUserId, date)) {
            if (slot.getStatus() == SlotStatus.AVAILABLE && inRange(slot.getStartTime(), startTime, endTime)) {
                slot.setStatus(SlotStatus.CANCELLED);
                appointmentSlotRepository.saveAndFlush(slot);
                closed++;
            }
        }
        log.info("Bỏ ca của bác sĩ {} ngày {} ({}–{}): đóng {} khung giờ còn trống",
                doctorUserId, date, startTime, endTime, closed);
    }

    private static boolean inRange(LocalTime slotStart, LocalTime from, LocalTime to) {
        return !slotStart.isBefore(from) && slotStart.isBefore(to);
    }
}
