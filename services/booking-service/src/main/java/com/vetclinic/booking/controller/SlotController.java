package com.vetclinic.booking.controller;

import com.vetclinic.booking.dto.AppointmentSlotResponse;
import com.vetclinic.booking.dto.AvailableTimeResponse;
import com.vetclinic.booking.dto.ClinicHourResponse;
import com.vetclinic.booking.dto.GenerateSlotsRequest;
import com.vetclinic.booking.service.AppointmentRequestService;
import com.vetclinic.booking.service.SlotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class SlotController {

    private final SlotService slotService;
    private final AppointmentRequestService appointmentRequestService;

    @GetMapping("/booking/available-times")
    public List<AvailableTimeResponse> getAvailableTimes(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return slotService.getAvailableTimes(date);
    }

    // Các mốc giờ khách chọn được khi gửi yêu cầu, kèm số chỗ còn lại
    @GetMapping("/booking/clinic-hours")
    public List<ClinicHourResponse> getClinicHours(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentRequestService.clinicHours(date);
    }

    // Nhân viên hoặc admin sinh khung giờ cho một bác sĩ trong một ngày, gọi lại không tạo trùng
    @PostMapping("/booking/slots/generate")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<AppointmentSlotResponse> generateSlots(@Valid @RequestBody GenerateSlotsRequest request) {
        return slotService.generateSlots(request.doctorUserId(), request.date());
    }
}
