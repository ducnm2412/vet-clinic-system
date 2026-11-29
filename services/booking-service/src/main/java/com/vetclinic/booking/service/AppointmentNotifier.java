package com.vetclinic.booking.service;

import com.vetclinic.booking.domain.Appointment;
import com.vetclinic.booking.domain.AppointmentSlot;
import com.vetclinic.booking.messaging.AppointmentNotificationEvent;
import com.vetclinic.booking.messaging.AppointmentNotificationEvent.Type;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.UUID;

// Phát sự kiện báo khách và bác sĩ về các bước của lịch đặt theo yêu cầu
@Component
@RequiredArgsConstructor
public class AppointmentNotifier {

    private final ApplicationEventPublisher events;
    private final DoctorDirectory doctorDirectory;

    // Báo đã nhận yêu cầu của khách
    public void requestReceived(Appointment a) {
        publish(Type.REQUEST_RECEIVED, a, null, null);
    }

    // Báo lịch đã được xếp bác sĩ
    public void confirmed(Appointment a) {
        publish(Type.CONFIRMED, a, doctorOf(a), doctorIdOf(a));
    }

    // Báo admin đề xuất giờ khác
    public void proposal(Appointment a) {
        publish(Type.PROPOSAL, a, doctorOf(a), null);
    }

    // Báo phòng khám huỷ lịch, báo cả bác sĩ nếu lịch đã được xếp
    public void cancelledByClinic(Appointment a, boolean doctorHadIt) {
        publish(Type.CANCELLED_BY_CLINIC, a, null, doctorHadIt ? doctorIdOf(a) : null);
    }

    // Báo khách yêu cầu bị huỷ vì quá giờ
    public void cancelledOverdue(Appointment a) {
        publish(Type.CANCELLED_OVERDUE, a, null, null);
    }

    // Báo bác sĩ khi khách tự huỷ lịch đã xếp
    public void cancelledByCustomer(Appointment a) {
        publish(Type.CANCELLED_BY_CUSTOMER, a, null, doctorIdOf(a));
    }

    private void publish(Type type, Appointment a, String doctorName, UUID doctorUserId) {
        events.publishEvent(new AppointmentNotificationEvent(type, a.getId(), a.getCustomerUserId(),
                a.getCustomerEmail(), a.getPetName(),
                a.getService() == null ? null : a.getService().getName(), a.getReason(), doctorName,
                a.effectiveDate(), a.effectiveStartTime(), a.effectiveEndTime(),
                a.getPreferredDate(), a.getPreferredTime(), doctorUserId));
    }

    private UUID doctorIdOf(Appointment a) {
        return a.getSlot() == null ? null : a.getSlot().getDoctorUserId();
    }

    // Lấy tên bác sĩ, lỗi thì trả null
    private String doctorOf(Appointment a) {
        AppointmentSlot slot = a.getSlot();
        if (slot == null) {
            return null;
        }
        UUID id = slot.getDoctorUserId();
        try {
            return doctorDirectory.activeDoctors().stream()
                    .filter(d -> id.equals(d.userId()))
                    .map(d -> d.fullName())
                    .filter(n -> n != null && !n.isBlank())
                    .findFirst().orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
