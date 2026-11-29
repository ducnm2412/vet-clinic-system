package com.vetclinic.order.scheduler;

import com.vetclinic.order.repository.OrderRepository;
import com.vetclinic.order.service.RefundProcessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Quét định kỳ các đơn đang chờ hoàn tiền và gọi cổng hoàn tự động. Lỗi tạm thời thì lượt sau thử lại. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PendingRefundJob {

    static final int BATCH_SIZE = 50;

    private final OrderRepository orderRepository;
    private final RefundProcessor processor;

    @Scheduled(fixedDelayString = "${order.refund.scan-interval-ms:60000}",
            initialDelayString = "${order.refund.scan-interval-ms:60000}")
    public void run() {
        List<UUID> ids = orderRepository.findPendingRefundOrderIds(PageRequest.ofSize(BATCH_SIZE));
        for (UUID id : ids) {
            try {
                processor.process(id);
            } catch (RuntimeException e) {
                // Một đơn lỗi không được chặn các đơn còn lại; lượt sau sẽ thử lại.
                log.error("Lỗi khi hoàn tiền đơn {}", id, e);
            }
        }
    }
}
