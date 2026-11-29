package com.vetclinic.payment.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Exchange của pet-service, nơi nhận sự kiện đơn thuốc vừa tạo
    public static final String PET_EVENTS_EXCHANGE = "pet.events";
    public static final String PRESCRIPTION_CREATED_QUEUE = "payment.prescription-created";
    private static final String ROUTING_KEY_PRESCRIPTION_CREATED = "prescription.created";

    // Exchange do payment-service sở hữu để phát sự kiện thanh toán
    public static final String PAYMENT_EVENTS_EXCHANGE = "payment.events";

    // Exchange của order-service, nơi nhận sự kiện hoá đơn tại quầy đã thu tiền
    public static final String ORDER_EVENTS_EXCHANGE = "order.events";
    public static final String INVOICE_PAID_QUEUE = "payment.order-invoice-paid";
    private static final String ROUTING_KEY_INVOICE_PAID = "order.invoice-paid";

    @Bean
    public TopicExchange orderEventsExchange() {
        return new TopicExchange(ORDER_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue invoicePaidQueue() {
        return new Queue(INVOICE_PAID_QUEUE, true);
    }

    @Bean
    public Binding invoicePaidBinding(Queue invoicePaidQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(invoicePaidQueue).to(orderEventsExchange).with(ROUTING_KEY_INVOICE_PAID);
    }

    @Bean
    public TopicExchange petEventsExchange() {
        return new TopicExchange(PET_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange paymentEventsExchange() {
        return new TopicExchange(PAYMENT_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue prescriptionCreatedQueue() {
        return new Queue(PRESCRIPTION_CREATED_QUEUE, true);
    }

    @Bean
    public Binding prescriptionCreatedBinding(Queue prescriptionCreatedQueue, TopicExchange petEventsExchange) {
        return BindingBuilder.bind(prescriptionCreatedQueue).to(petEventsExchange)
                .with(ROUTING_KEY_PRESCRIPTION_CREATED);
    }

    // Chuyển message JSON thành record Java
    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
