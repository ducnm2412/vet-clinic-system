package com.vetclinic.payment.messaging;

import com.vetclinic.payment.domain.Payment;
import com.vetclinic.payment.domain.PaymentStatus;
import com.vetclinic.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Gọi thẳng listener để kiểm tra logic tạo khoản thu, không đi qua RabbitMQ
@SpringBootTest(properties = "eureka.client.enabled=false")
@Transactional
class PrescriptionCreatedEventListenerTest {

    @Autowired
    private PrescriptionCreatedEventListener listener;

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void onPrescriptionCreated_createsPendingAmountPaymentWithItems() {
        UUID medicalRecordId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        UUID customerUserId = UUID.randomUUID();
        PrescriptionCreatedEvent event = new PrescriptionCreatedEvent(medicalRecordId, appointmentId, customerUserId,
                List.of(new PrescriptionCreatedEvent.Item("Amoxicillin", "250mg", "2x/day", 7, new BigDecimal("12000"))),
                "Khám, tư vấn & điều trị bệnh", new BigDecimal("150000"));

        listener.onPrescriptionCreated(event);

        Optional<Payment> found = paymentRepository.findByMedicalRecordId(medicalRecordId);
        assertThat(found).isPresent();
        assertThat(found.get().getAppointmentId()).isEqualTo(appointmentId);
        assertThat(found.get().getCustomerUserId()).isEqualTo(customerUserId);
        assertThat(found.get().getStatus()).isEqualTo(PaymentStatus.PENDING_AMOUNT);
        assertThat(found.get().getAmount()).isNull();
        assertThat(found.get().getItems()).hasSize(1);
        assertThat(found.get().getItems().get(0).getMedicationName()).isEqualTo("Amoxicillin");
        assertThat(found.get().getItems().get(0).getDosage()).isEqualTo("250mg");
        assertThat(found.get().getItems().get(0).getFrequency()).isEqualTo("2x/day");
        assertThat(found.get().getItems().get(0).getDurationDays()).isEqualTo(7);
        // Đơn giá lấy theo lúc kê, số lượng để quầy nhập
        assertThat(found.get().getItems().get(0).getUnitPrice()).isEqualByComparingTo("12000");
        assertThat(found.get().getItems().get(0).getQuantity()).isNull();
        // Tiền dịch vụ đi kèm phiếu cùng tiền thuốc
        assertThat(found.get().getServiceName()).isEqualTo("Khám, tư vấn & điều trị bệnh");
        assertThat(found.get().getServiceAmount()).isEqualByComparingTo("150000");
    }

    @Test
    void onPrescriptionCreated_redelivered_doesNotCreateDuplicatePayment() {
        UUID medicalRecordId = UUID.randomUUID();
        PrescriptionCreatedEvent event = new PrescriptionCreatedEvent(medicalRecordId, UUID.randomUUID(),
                UUID.randomUUID(), List.of(new PrescriptionCreatedEvent.Item("DrugA", "1 tab", "1x/day", 5, null)), null, null);

        // Giả lập message giao lại bằng cách gọi listener hai lần
        listener.onPrescriptionCreated(event);
        listener.onPrescriptionCreated(event);

        assertThat(paymentRepository.findAll()).hasSize(1);
    }
}
