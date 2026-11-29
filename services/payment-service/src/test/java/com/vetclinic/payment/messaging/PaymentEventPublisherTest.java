package com.vetclinic.payment.messaging;

import com.vetclinic.payment.domain.Payment;
import com.vetclinic.payment.domain.PaymentStatus;
import com.vetclinic.payment.repository.PaymentRepository;
import com.vetclinic.payment.service.PaymentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Không dùng transaction trong test để sự kiện được gửi sau commit thật
@SpringBootTest(properties = "eureka.client.enabled=false")
class PaymentEventPublisherTest {

    private static final String TEST_QUEUE = "test.payment-completed";

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @AfterEach
    void cleanup() {
        amqpAdmin.deleteQueue(TEST_QUEUE);
        paymentRepository.deleteAll();
    }

    @Test
    void confirmCash_afterCommit_publishesPaymentCompletedEventToRabbitMQ() {
        // Queue không tự xoá để nhận được nhiều lần
        Queue queue = new Queue(TEST_QUEUE, false, false, false);
        TopicExchange exchange = new TopicExchange(RabbitMQConfig.PAYMENT_EVENTS_EXCHANGE, true, false);
        Binding binding = BindingBuilder.bind(queue).to(exchange).with("payment.completed");
        amqpAdmin.declareQueue(queue);
        amqpAdmin.declareBinding(binding);

        UUID medicalRecordId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        Payment payment = paymentRepository.saveAndFlush(Payment.builder()
                .medicalRecordId(medicalRecordId)
                .appointmentId(appointmentId)
                .customerUserId(UUID.randomUUID())
                .status(PaymentStatus.PENDING_PAYMENT)
                .amount(new BigDecimal("150000"))
                .build());

        paymentService.confirmCash(payment.getId());

        PaymentCompletedEvent event = (PaymentCompletedEvent) rabbitTemplate.receiveAndConvert(TEST_QUEUE, 5000);

        assertThat(event).isNotNull();
        assertThat(event.paymentId()).isEqualTo(payment.getId());
        assertThat(event.medicalRecordId()).isEqualTo(medicalRecordId);
        assertThat(event.appointmentId()).isEqualTo(appointmentId);
    }

    @Test
    void setAmount_afterCommit_publishesAmountSetEventToRabbitMQ() {
        Queue queue = new Queue(TEST_QUEUE, false, false, false);
        TopicExchange exchange = new TopicExchange(RabbitMQConfig.PAYMENT_EVENTS_EXCHANGE, true, false);
        amqpAdmin.declareQueue(queue);
        amqpAdmin.declareBinding(BindingBuilder.bind(queue).to(exchange).with("payment.amount-set"));

        UUID customerUserId = UUID.randomUUID();
        Payment payment = paymentRepository.saveAndFlush(Payment.builder()
                .medicalRecordId(UUID.randomUUID())
                .appointmentId(UUID.randomUUID())
                .customerUserId(customerUserId)
                .status(PaymentStatus.PENDING_AMOUNT)
                .build());

        paymentService.setAmount(payment.getId(), new BigDecimal("150000"));

        PaymentAmountSetEvent event = (PaymentAmountSetEvent) rabbitTemplate.receiveAndConvert(TEST_QUEUE, 5000);

        assertThat(event).isNotNull();
        assertThat(event.paymentId()).isEqualTo(payment.getId());
        assertThat(event.customerUserId()).isEqualTo(customerUserId);
        assertThat(event.amount()).isEqualByComparingTo("150000");
        // Mỗi lần chốt số tiền chỉ có một sự kiện
        assertThat(rabbitTemplate.receiveAndConvert(TEST_QUEUE, 1000)).isNull();
    }

    @Test
    void confirmCash_calledAgainWhenAlreadyCompleted_doesNotPublishDuplicateEvent() {
        // Queue không tự xoá để nhận được nhiều lần
        Queue queue = new Queue(TEST_QUEUE, false, false, false);
        TopicExchange exchange = new TopicExchange(RabbitMQConfig.PAYMENT_EVENTS_EXCHANGE, true, false);
        Binding binding = BindingBuilder.bind(queue).to(exchange).with("payment.completed");
        amqpAdmin.declareQueue(queue);
        amqpAdmin.declareBinding(binding);

        Payment payment = paymentRepository.saveAndFlush(Payment.builder()
                .medicalRecordId(UUID.randomUUID())
                .appointmentId(UUID.randomUUID())
                .customerUserId(UUID.randomUUID())
                .status(PaymentStatus.PENDING_PAYMENT)
                .amount(new BigDecimal("150000"))
                .build());

        paymentService.confirmCash(payment.getId());
        assertThat(rabbitTemplate.receiveAndConvert(TEST_QUEUE, 5000)).isNotNull();

        // Xác nhận lần hai thì không gửi thêm sự kiện
        paymentService.confirmCash(payment.getId());
        assertThat(rabbitTemplate.receiveAndConvert(TEST_QUEUE, 2000)).isNull();
    }
}
