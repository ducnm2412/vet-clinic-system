package com.vetclinic.pet.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

// Yêu cầu nhân viên tạo hồ sơ thú cưng hộ khách, chủ nuôi nằm trong request
public record PetForOwnerRequest(
        @NotNull UUID ownerUserId,
        @NotNull @Valid PetRequest pet
) {
}
