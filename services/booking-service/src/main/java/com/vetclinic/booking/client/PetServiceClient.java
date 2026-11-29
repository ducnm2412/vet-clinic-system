package com.vetclinic.booking.client;

import com.vetclinic.booking.dto.PetResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

// Gọi pet-service lấy hồ sơ thú cưng, chuyển nguyên token để pet-service tự kiểm quyền sở hữu
@FeignClient(name = "pet-service")
public interface PetServiceClient {

    // Lấy thú cưng của chính khách đang gọi, không phải của họ thì trả 404
    @GetMapping("/pets/me/{petId}")
    PetResponse getMyPet(@PathVariable("petId") UUID petId, @RequestHeader("Authorization") String bearerToken);

    // Tra cứu thú cưng cho bác sĩ và nhân viên
    @GetMapping("/pets/{petId}")
    PetResponse getPetById(@PathVariable("petId") UUID petId, @RequestHeader("Authorization") String bearerToken);
}
