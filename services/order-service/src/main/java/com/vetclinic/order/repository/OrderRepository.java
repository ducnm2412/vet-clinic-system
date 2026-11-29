package com.vetclinic.order.repository;

import com.vetclinic.order.domain.Order;
import com.vetclinic.order.domain.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    Optional<Order> findByOrderCode(String orderCode);

    boolean existsByOrderCode(String orderCode);

    Optional<Order> findByGatewayTxnRef(String gatewayTxnRef);

    // Khoá dòng khi huỷ đơn để không ghi đè kết quả thanh toán
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") UUID id);

    // Lấy id các đơn online chưa trả đã quá hạn
    @Query("""
            select o.id from Order o
            where o.paymentMethod = com.vetclinic.order.domain.PaymentMethod.ONLINE
              and o.paymentStatus = com.vetclinic.order.domain.PaymentStatus.UNPAID
              and o.status = com.vetclinic.order.domain.OrderStatus.PENDING
              and o.paymentExpiresAt < :now
            order by o.paymentExpiresAt""")
    List<UUID> findExpiredUnpaidOnlineOrderIds(@Param("now") Instant now, Pageable pageable);

    // Lấy id các đơn đang chờ hoàn tiền tự động
    @Query("""
            select o.id from Order o
            where o.refundStatus = com.vetclinic.order.domain.RefundStatus.PENDING
            order by o.updatedAt""")
    List<UUID> findPendingRefundOrderIds(Pageable pageable);

    // Lấy id các đơn online đã chuyển sang đang giao trước một mốc thời gian
    @Query("""
            select o.id from Order o
            where o.status = com.vetclinic.order.domain.OrderStatus.SHIPPING
              and o.channel <> com.vetclinic.order.domain.OrderChannel.COUNTER
              and (select max(h.createdAt) from OrderStatusHistory h
                   where h.order.id = o.id
                     and h.toStatus = com.vetclinic.order.domain.OrderStatus.SHIPPING) < :shippedBefore
            order by o.createdAt""")
    List<UUID> findShippingOrderIdsShippedBefore(@Param("shippedBefore") Instant shippedBefore, Pageable pageable);

    // Khoá dòng khi xử lý kết quả cổng để tránh ghi đè
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.gatewayTxnRef = :txnRef")
    Optional<Order> findByGatewayTxnRefForUpdate(@Param("txnRef") String txnRef);

    // Kiểm tra khoản khám đã nằm trong hoá đơn nào chưa
    boolean existsByExamPaymentId(UUID examPaymentId);

    Optional<Order> findByExamPaymentId(UUID examPaymentId);

    // Danh sách đơn của khách, ẩn hoá đơn quầy bị huỷ khi chưa thu
    @Query("""
            select o from Order o
            where o.userId = :userId
              and not (o.channel = com.vetclinic.order.domain.OrderChannel.COUNTER
                       and o.status = com.vetclinic.order.domain.OrderStatus.CANCELLED
                       and o.paymentStatus = com.vetclinic.order.domain.PaymentStatus.UNPAID)
            order by o.createdAt desc""")
    Page<Order> findByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId, Pageable pageable);

    // Đếm số đơn mỗi nhân viên được giao và lần giao gần nhất
    @Query("""
            select o.assignedStaffId, count(o), max(o.assignedAt) from Order o
            where o.assignedStaffId in :ids and o.assignedAt >= :since
            group by o.assignedStaffId""")
    List<Object[]> assignmentLoad(@Param("ids") java.util.Collection<UUID> ids, @Param("since") Instant since);

    // Đơn của một nhân viên phụ trách, lọc theo trạng thái
    @Query("select o from Order o where o.assignedStaffId = :staffId and (:status is null or o.status = :status) "
            + "order by o.createdAt desc")
    Page<Order> findAssignedTo(@Param("staffId") UUID staffId, @Param("status") OrderStatus status, Pageable pageable);

    // Nhân viên xem toàn bộ đơn, lọc theo trạng thái
    @Query("select o from Order o where (:status is null or o.status = :status) order by o.createdAt desc")
    Page<Order> findAllByStatus(@Param("status") OrderStatus status, Pageable pageable);

    // Số liệu thống kê theo ngày giờ Việt Nam cho reporting-service

    // Đếm đơn tạo mỗi ngày, hoá đơn quầy tính từ lúc thu tiền
    @Query(value = """
            SELECT CAST((CASE WHEN channel = 'COUNTER' THEN paid_at ELSE created_at END) AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) AS day,
                   COUNT(*)
            FROM orders
            WHERE (channel = 'ONLINE' AND created_at >= :start AND created_at < :end)
               OR (channel = 'COUNTER' AND paid_at >= :start AND paid_at < :end)
            GROUP BY day""", nativeQuery = true)
    List<Object[]> countCreatedPerDay(@Param("start") Instant start, @Param("end") Instant end);

    // Doanh thu mỗi ngày tính lúc đơn hoàn tất, trừ tiền khám để không tính trùng
    @Query(value = """
            SELECT CAST(completed_at AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) AS day, COUNT(*), COALESCE(SUM(total - exam_amount), 0)
            FROM orders WHERE status = 'COMPLETED' AND completed_at >= :start AND completed_at < :end
            GROUP BY day""", nativeQuery = true)
    List<Object[]> sumCompletedPerDay(@Param("start") Instant start, @Param("end") Instant end);

    @Query(value = """
            SELECT CAST(cancelled_at AT TIME ZONE 'Asia/Ho_Chi_Minh' AS date) AS day, COUNT(*)
            FROM orders WHERE status = 'CANCELLED' AND cancelled_at >= :start AND cancelled_at < :end
              AND NOT (channel = 'COUNTER' AND paid_at IS NULL)
            GROUP BY day""", nativeQuery = true)
    List<Object[]> countCancelledPerDay(@Param("start") Instant start, @Param("end") Instant end);
}
