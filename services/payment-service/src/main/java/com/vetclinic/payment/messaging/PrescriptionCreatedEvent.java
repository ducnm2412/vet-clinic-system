package com.vetclinic.payment.messaging;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

// Sự kiện đơn thuốc vừa được tạo do pet-service phát
public record PrescriptionCreatedEvent(
        UUID medicalRecordId,
        UUID appointmentId,
        UUID customerUserId,
        List<Item> items,
        // Dịch vụ của lịch hẹn và giá tham khảo, có thể null
        String serviceName,
        BigDecimal servicePrice
) {
    // Một dòng thuốc kèm đơn giá lúc kê, null nếu chưa có giá
    public record Item(String medicationName, String dosage, String frequency, Integer durationDays,
                       BigDecimal unitPrice) {
    }
}
