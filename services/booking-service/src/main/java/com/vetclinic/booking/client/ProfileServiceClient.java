package com.vetclinic.booking.client;

import com.vetclinic.booking.dto.DoctorSummaryResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

// Gọi profile-service qua Eureka theo tên service, không cần URL cứng
@FeignClient(name = "profile-service")
public interface ProfileServiceClient {


    // Lấy danh sách bác sĩ công khai, dùng để tự sinh slot cho mọi bác sĩ
    @GetMapping("/profile/doctors")
    List<DoctorSummaryResponse> listDoctors();
}
