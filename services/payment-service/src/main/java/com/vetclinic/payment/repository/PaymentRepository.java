package com.vetclinic.payment.repository;

import com.vetclinic.payment.domain.Payment;
import com.vetclinic.payment.domain.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByMedicalRecordId(UUID medicalRecordId);

    // Lấy các khoản đang chờ nhập tiền hoặc chờ thu tiền
    List<Payment> findByStatusInOrderByCreatedAtAsc(List<PaymentStatus> statuses);

    // Tổng tiền đã thu gộp theo ngày giờ Việt Nam
    @Query(value = """
            SELECT CAST(paid_at AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) AS day, COUNT(*), COALESCE(SUM(amount), 0)
            FROM payments WHERE status = 'COMPLETED' AND paid_at >= :start AND paid_at < :end
            GROUP BY day""", nativeQuery = true)
    List<Object[]> sumCompletedPerDay(@Param("start") Instant start, @Param("end") Instant end);
}
