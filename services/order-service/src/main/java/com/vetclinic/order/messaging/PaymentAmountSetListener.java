package com.vetclinic.order.messaging;

import com.vetclinic.order.service.ExamInvoiceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Khoản khám có số tiền thì lập sẵn hoá đơn chờ thanh toán
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentAmountSetListener {

    private final ExamInvoiceService examInvoiceService;

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_AMOUNT_SET_QUEUE)
    public void onAmountSet(PaymentAmountSetEvent event) {
        try {
            examInvoiceService.createFromAmountSet(event);
        } catch (RuntimeException e) {
            // Không ném lỗi ra để tránh lặp lại vô hạn, hoá đơn sẽ được tạo bù sau
            log.error("Không tạo được hoá đơn chờ cho khoản khám {}", event == null ? null : event.paymentId(), e);
        }
    }
}
