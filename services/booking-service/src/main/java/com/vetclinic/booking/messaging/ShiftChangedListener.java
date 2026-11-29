package com.vetclinic.booking.messaging;

import com.vetclinic.booking.service.DoctorShiftService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Mở hoặc đóng giờ khám ngay khi ca trực thay đổi
@Slf4j
@Component
@RequiredArgsConstructor
public class ShiftChangedListener {

    private final DoctorShiftService doctorShiftService;

    @RabbitListener(queues = RabbitMQConfig.STAFF_SHIFT_QUEUE)
    public void onShiftChanged(ShiftChangedEvent event) {
        log.info("Nhận sự kiện ca trực: user={} ngày={} added={}", event.userId(), event.date(), event.added());
        if (event.added()) {
            doctorShiftService.addShift(event.userId(), event.date(), event.startTime(), event.endTime());
        } else {
            doctorShiftService.removeShift(event.userId(), event.date(), event.startTime(), event.endTime());
        }
    }
}
