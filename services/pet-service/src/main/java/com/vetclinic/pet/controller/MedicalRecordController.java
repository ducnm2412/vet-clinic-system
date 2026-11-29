package com.vetclinic.pet.controller;

import com.vetclinic.pet.dto.MedicalRecordRequest;
import com.vetclinic.pet.dto.MedicalRecordResponse;
import com.vetclinic.pet.security.RoleUtils;
import com.vetclinic.pet.security.jwt.AuthenticatedUser;
import com.vetclinic.pet.service.MedicalRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// API bệnh án theo lịch hẹn: lập, sửa, giao thuốc và các hàng đợi liên quan
@RestController
@RequestMapping("/medical-records")
@RequiredArgsConstructor
public class MedicalRecordController {

    private final MedicalRecordService medicalRecordService;

    // Tạo mới hoặc cập nhật bệnh án của một lịch hẹn, mỗi lịch chỉ có một bệnh án
    @PutMapping("/by-appointment/{appointmentId}")
    @PreAuthorize("hasRole('DOCTOR')")
    public MedicalRecordResponse createOrUpdate(@PathVariable UUID appointmentId,
                                               @Valid @RequestBody MedicalRecordRequest request,
                                               @RequestHeader("Authorization") String bearerToken) {
        // Chuyển tiếp token của bác sĩ sang booking-service để kiểm tra lịch hẹn
        return medicalRecordService.createOrUpdate(appointmentId, request, bearerToken);
    }

    @GetMapping("/by-appointment/{appointmentId}")
    @PreAuthorize("hasAnyRole('CUSTOMER','DOCTOR','STAFF','ADMIN')")
    public MedicalRecordResponse getByAppointment(@PathVariable UUID appointmentId,
                                                 @AuthenticationPrincipal AuthenticatedUser me,
                                                 Authentication authentication) {
        boolean privileged = RoleUtils.hasAnyRole(authentication, "DOCTOR", "STAFF", "ADMIN");
        return medicalRecordService.getByAppointment(appointmentId, me.userId(), privileged);
    }

    // Quầy giao thuốc sau khi khách đã thanh toán, đơn chưa trả tiền thì báo 409
    @PutMapping("/by-appointment/{appointmentId}/receive")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public MedicalRecordResponse receive(@PathVariable UUID appointmentId) {
        return medicalRecordService.receive(appointmentId);
    }

    // Hàng đợi đơn đã thanh toán đang chờ quầy giao thuốc
    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<MedicalRecordResponse> paidQueue() {
        return medicalRecordService.listPaidQueue();
    }

    // Danh sách bệnh án còn treo của bác sĩ đang đăng nhập
    @GetMapping("/mine/outstanding")
    @PreAuthorize("hasRole('DOCTOR')")
    public List<MedicalRecordResponse> myOutstanding(@AuthenticationPrincipal AuthenticatedUser me) {
        return medicalRecordService.listOutstandingOf(me.userId());
    }
}
