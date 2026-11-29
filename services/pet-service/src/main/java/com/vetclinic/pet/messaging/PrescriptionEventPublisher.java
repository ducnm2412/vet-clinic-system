package com.vetclinic.pet.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PrescriptionEventPublisher {

    private static final String ROUTING_KEY_PRESCRIPTION_CREATED = "prescription.created";

    private final RabbitTemplate rabbitTemplate;

    // Chỉ phát sự kiện sau khi giao dịch lưu đơn thuốc đã commit
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPrescriptionCreated(PrescriptionCreatedEvent event) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.PET_EVENTS_EXCHANGE, ROUTING_KEY_PRESCRIPTION_CREATED, event);
        log.info("Đã phát prescription.created cho medicalRecordId={}", event.medicalRecordId());
    }
}
