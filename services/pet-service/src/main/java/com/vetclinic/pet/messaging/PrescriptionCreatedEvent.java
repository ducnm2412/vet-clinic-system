package com.vetclinic.pet.messaging;

import com.vetclinic.pet.domain.MedicalRecord;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

// Sự kiện phát khi bác sĩ kê đơn lần đầu để payment-service tạo phiếu thu
// Đơn giá chốt theo danh mục lúc kê, null khi thuốc chưa có giá
public record PrescriptionCreatedEvent(
        UUID medicalRecordId,
        UUID appointmentId,
        UUID customerUserId,
        List<Item> items,
        // Dịch vụ khách đã đặt và giá của nó, null khi lịch không chọn dịch vụ
        String serviceName,
        BigDecimal servicePrice
) {
    public record Item(String medicationName, String dosage, String frequency, Integer durationDays,
                       BigDecimal unitPrice) {
    }

    // Dựng sự kiện từ bệnh án, tra giá từng thuốc theo tên
    public static PrescriptionCreatedEvent of(MedicalRecord record, Function<String, BigDecimal> priceOf,
                                              String serviceName, BigDecimal servicePrice) {
        return new PrescriptionCreatedEvent(record.getId(), record.getAppointmentId(), record.getCustomerUserId(),
                record.getPrescriptionItems().stream()
                        .map(item -> new Item(item.getMedicationName(), item.getDosage(), item.getFrequency(),
                                item.getDurationDays(), priceOf.apply(item.getMedicationName())))
                        .toList(),
                serviceName, servicePrice);
    }
}
