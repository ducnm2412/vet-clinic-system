package com.vetclinic.pet.messaging;

import com.vetclinic.pet.service.PetService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Xóa thú cưng của người dùng khi tài khoản bị xóa
@Slf4j
@Component
@RequiredArgsConstructor
public class UserDeletedListener {

    private final PetService petService;

    @RabbitListener(queues = RabbitMQConfig.USER_DELETED_QUEUE)
    public void onUserDeleted(UserDeletedEvent event) {
        log.info("Nhận sự kiện user.deleted cho userId={}", event.userId());
        petService.deleteAllOf(event.userId());
    }
}
