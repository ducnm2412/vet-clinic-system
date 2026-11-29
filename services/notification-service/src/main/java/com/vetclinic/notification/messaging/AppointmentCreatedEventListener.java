package com.vetclinic.notification.messaging;

import com.vetclinic.notification.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Gửi email xác nhận khi khách đặt lịch khám
@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentCreatedEventListener {

    private final EmailService emailService;

    @RabbitListener(queues = RabbitMQConfig.APPOINTMENT_CREATED_QUEUE)
    public void onAppointmentCreated(AppointmentCreatedEvent event) {
        // Không có email thì bỏ qua, không ném lỗi để RabbitMQ khỏi thử lại vô ích
        if (event.customerEmail() == null || event.customerEmail().isBlank()) {
            log.warn("Skip appointment confirmation: no customer email, appointmentId={}", event.appointmentId());
            return;
        }
        emailService.sendAppointmentConfirmation(event);
        log.info("Processed appointment.created event for appointmentId={}", event.appointmentId());
    }
}
