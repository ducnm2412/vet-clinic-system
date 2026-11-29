package com.vetclinic.notification.messaging;

import com.vetclinic.notification.service.EmailService;
import com.vetclinic.notification.service.InAppNotificationFactory;
import com.vetclinic.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Báo khách về lịch hẹn qua thông báo trong app và email
@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentNotificationEventListener {

    private final EmailService emailService;
    private final NotificationService notificationService;

    @RabbitListener(queues = RabbitMQConfig.APPOINTMENT_NOTIFICATION_QUEUE)
    public void onAppointmentNotification(AppointmentNotificationEvent event) {
        // Khách tự huỷ thì không cần báo lại khách
        if ("CANCELLED_BY_CUSTOMER".equals(event.type())) {
            return;
        }
        // Lưu thông báo trong app trước để tránh lưu trùng khi gửi email lỗi và bị thử lại
        boolean known = saveInApp(event);

        // Không có email thì bỏ qua, không ném lỗi
        if (event.customerEmail() == null || event.customerEmail().isBlank()) {
            log.warn("Skip appointment notification email {}: no customer email, appointmentId={}", event.type(),
                    event.appointmentId());
            return;
        }
        if (!emailService.sendAppointmentNotification(event)) {
            if (!known) {
                log.warn("Skip appointment notification: unknown type {}, appointmentId={}", event.type(),
                        event.appointmentId());
            }
            return;
        }
        log.info("Processed appointment.notification {} for appointmentId={}", event.type(), event.appointmentId());
    }

    // Trả true nếu biết loại sự kiện này
    private boolean saveInApp(AppointmentNotificationEvent event) {
        var content = InAppNotificationFactory.forAppointment(event);
        if (content.isEmpty()) {
            return false;
        }
        if (event.customerUserId() == null) {
            log.warn("Skip in-app notification {}: no customerUserId, appointmentId={}", event.type(),
                    event.appointmentId());
            return true;
        }
        notificationService.create(event.customerUserId(), event.type(), content.get().title(),
                content.get().message(), content.get().link());
        return true;
    }
}
