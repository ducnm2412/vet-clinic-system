package com.vetclinic.booking.messaging;

import com.vetclinic.booking.service.AppointmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Nhận sự kiện bệnh án mới để chuyển lịch hẹn sang đã khám
@Slf4j
@Component
@RequiredArgsConstructor
public class PrescriptionCreatedListener {

    private final AppointmentService appointmentService;

    @RabbitListener(queues = RabbitMQConfig.PRESCRIPTION_CREATED_QUEUE)
    public void onPrescriptionCreated(PrescriptionCreatedEvent event) {
        if (event == null || event.appointmentId() == null) {
            // Không ném lỗi, tránh RabbitMQ giao lại message hỏng mãi
            log.warn("Bỏ qua prescription.created thiếu appointmentId");
            return;
        }
        appointmentService.completeAfterExam(event.appointmentId());
    }
}
