package com.vetclinic.product.dto;

import com.vetclinic.product.domain.PrescriptionTemplate;

import java.util.UUID;

// Thông tin gọn của một đơn mẫu
public record PrescriptionTemplateSummary(
        UUID id,
        String name,
        String diagnosis,
        int itemCount
) {
    public static PrescriptionTemplateSummary from(PrescriptionTemplate t) {
        return new PrescriptionTemplateSummary(t.getId(), t.getName(), t.getDiagnosis(), t.getItems().size());
    }
}
