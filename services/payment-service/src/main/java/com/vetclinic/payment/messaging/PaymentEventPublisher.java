package com.vetclinic.payment.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventPublisher {

    private static final String ROUTING_KEY_PAYMENT_COMPLETED = "payment.completed";
    private static final String ROUTING_KEY_AMOUNT_SET = "payment.amount-set";
    private static final String ROUTING_KEY_DISPENSED = "payment.dispensed";

    private final RabbitTemplate rabbitTemplate;

    // Chỉ gửi sự kiện thanh toán xong sau khi transaction đã commit
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.PAYMENT_EVENTS_EXCHANGE, ROUTING_KEY_PAYMENT_COMPLETED, event);
        log.info("Published payment.completed event for paymentId={}, medicalRecordId={}",
                event.paymentId(), event.medicalRecordId());
    }

    // Chỉ gửi sự kiện chốt số tiền sau khi transaction đã commit
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAmountSet(PaymentAmountSetEvent event) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.PAYMENT_EVENTS_EXCHANGE, ROUTING_KEY_AMOUNT_SET, event);
        log.info("Published payment.amount-set event for paymentId={}, amount={}", event.paymentId(), event.amount());
    }

    // Chỉ báo trừ kho thuốc sau khi phiếu thu đã commit
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPrescriptionDispensed(PrescriptionDispensedEvent event) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.PAYMENT_EVENTS_EXCHANGE, ROUTING_KEY_DISPENSED, event);
        log.info("Published payment.dispensed event for paymentId={}, {} thuoc", event.paymentId(), event.lines().size());
    }
}
