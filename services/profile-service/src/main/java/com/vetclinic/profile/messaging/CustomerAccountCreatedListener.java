package com.vetclinic.profile.messaging;

import com.vetclinic.profile.service.CustomerProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Tạo sẵn hồ sơ kèm số điện thoại khi nhân viên mở tài khoản cho khách tại quầy
@Slf4j
@Component
@RequiredArgsConstructor
public class CustomerAccountCreatedListener {

    private final CustomerProfileService customerProfileService;

    @RabbitListener(queues = RabbitMQConfig.CUSTOMER_CREATED_QUEUE)
    public void onCustomerAccountCreated(CustomerAccountCreatedEvent event) {
        customerProfileService.ensureProfileWithPhone(event.userId(), event.phone());
        log.info("Đã tạo hồ sơ khách cho userId={} (mở tại quầy)", event.userId());
    }
}
