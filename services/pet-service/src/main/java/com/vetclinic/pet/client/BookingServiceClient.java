package com.vetclinic.pet.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.util.UUID;

// Gọi booking-service khi bác sĩ lập bệnh án để xác thực lịch hẹn,
// lấy thú cưng, khách và bác sĩ từ nguồn tin cậy thay vì từ client
@FeignClient(name = "booking-service")
public interface BookingServiceClient {

    @GetMapping("/booking/appointments/{appointmentId}")
    AppointmentRef getAppointment(@PathVariable("appointmentId") UUID appointmentId,
                                 @RequestHeader("Authorization") String bearerToken);

    // Chỉ lấy các trường bệnh án và phiếu thu cần, kèm tên và giá dịch vụ
    record AppointmentRef(UUID id, UUID petId, UUID customerUserId, UUID doctorUserId, String status,
                          String billingServiceName, BigDecimal billingServicePrice) {

        // Hàm tạo rút gọn khi không cần thông tin dịch vụ
        public AppointmentRef(UUID id, UUID petId, UUID customerUserId, UUID doctorUserId, String status) {
            this(id, petId, customerUserId, doctorUserId, status, null, null);
        }
    }
}
