package com.vetclinic.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.UUID;

// Sự kiện kê đơn từ pet-service, chỉ lấy các trường cần dùng
@JsonIgnoreProperties(ignoreUnknown = true)
public record PrescriptionCreatedEvent(UUID medicalRecordId, List<Item> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(String medicationName) {
    }

    public int drugCount() {
        return items == null ? 0 : items.size();
    }
}
