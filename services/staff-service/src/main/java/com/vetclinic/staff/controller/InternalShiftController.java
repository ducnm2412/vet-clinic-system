package com.vetclinic.staff.controller;

import com.vetclinic.staff.repository.ShiftRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// API nội bộ về ca trực, chỉ gọi được bằng khóa nội bộ
@RestController
@RequestMapping("/internal/shifts")
@RequiredArgsConstructor
public class InternalShiftController {

    private final ShiftRepository shiftRepository;

    // Lấy id những người có ca trong ngày
    @GetMapping("/user-ids")
    public List<UUID> userIdsOnShift(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return shiftRepository.findUserIdsWithShiftOn(date);
    }
}
