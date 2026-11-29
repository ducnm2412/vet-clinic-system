package com.vetclinic.booking.repository;

import com.vetclinic.booking.domain.Appointment;
import com.vetclinic.booking.domain.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    Optional<Appointment> findBySlotId(UUID slotId);

    List<Appointment> findByCustomerUserId(UUID customerUserId);

    // Lọc lịch theo ngày, trạng thái, bác sĩ; tham số null thì bỏ qua điều kiện
    // Ép kiểu tham số cho PostgreSQL, LEFT JOIN để giữ lịch chưa có slot
    @Query("SELECT a FROM Appointment a LEFT JOIN a.slot s " +
            "WHERE (CAST(:date AS date) IS NULL OR COALESCE(s.date, a.preferredDate) = :date) " +
            "AND (CAST(:status AS string) IS NULL OR a.status = :status) " +
            "AND (CAST(:doctorUserId AS string) IS NULL OR s.doctorUserId = :doctorUserId) " +
            "ORDER BY COALESCE(s.date, a.preferredDate), COALESCE(s.startTime, a.preferredTime)")
    List<Appointment> search(@Param("date") LocalDate date, @Param("status") AppointmentStatus status,
                              @Param("doctorUserId") UUID doctorUserId);

    // Đếm lịch chưa huỷ của bác sĩ trong ngày, dùng để chọn bác sĩ ít việc
    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.slot.doctorUserId = :doctorUserId " +
            "AND a.slot.date = :date AND a.status <> com.vetclinic.booking.domain.AppointmentStatus.CANCELLED")
    long countActiveAppointmentsForDoctorOnDate(@Param("doctorUserId") UUID doctorUserId,
                                                 @Param("date") LocalDate date);

    // Đếm lịch theo trạng thái cho thống kê, tính theo ngày khám
    String STATUS_COUNTS = "COUNT(*), " +
            "COUNT(*) FILTER (WHERE a.status IN ('PENDING', 'AWAITING_ASSIGNMENT', 'AWAITING_CUSTOMER')), " +
            "COUNT(*) FILTER (WHERE a.status = 'CONFIRMED'), " +
            "COUNT(*) FILTER (WHERE a.status = 'COMPLETED'), COUNT(*) FILTER (WHERE a.status = 'CANCELLED'), " +
            "COUNT(*) FILTER (WHERE a.status = 'NO_SHOW') ";

    // Lịch chưa có slot thì tính theo ngày khách mong muốn
    @Query(value = "SELECT COALESCE(s.date, a.preferred_date), " + STATUS_COUNTS +
            "FROM appointments a LEFT JOIN appointment_slots s ON s.id = a.slot_id " +
            "WHERE COALESCE(s.date, a.preferred_date) BETWEEN :from AND :to " +
            "GROUP BY COALESCE(s.date, a.preferred_date)", nativeQuery = true)
    List<Object[]> countByDayAndStatus(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(value = "SELECT s.doctor_user_id, " + STATUS_COUNTS +
            "FROM appointments a JOIN appointment_slots s ON s.id = a.slot_id " +
            "WHERE s.date BETWEEN :from AND :to GROUP BY s.doctor_user_id", nativeQuery = true)
    List<Object[]> countByDoctorAndStatus(@Param("from") LocalDate from, @Param("to") LocalDate to);

    // Điều kiện một lịch đang chiếm khung giờ: chưa huỷ và có slot hoặc đang chờ xếp ở giờ đó
    String OCCUPIES_TIME = "a.status <> com.vetclinic.booking.domain.AppointmentStatus.CANCELLED AND (" +
            "(s IS NOT NULL AND s.date = :date AND s.startTime = :time) " +
            "OR (s IS NULL AND a.status = com.vetclinic.booking.domain.AppointmentStatus.AWAITING_ASSIGNMENT " +
            "AND a.preferredDate = :date AND a.preferredTime = :time))";

    // Đếm số lịch đang chiếm khung giờ này
    @Query("SELECT COUNT(a) FROM Appointment a LEFT JOIN a.slot s WHERE " + OCCUPIES_TIME)
    long countOccupying(@Param("date") LocalDate date, @Param("time") LocalTime time);

    // Đếm lịch đang chiếm khung giờ này của một thú cưng
    @Query("SELECT COUNT(a) FROM Appointment a LEFT JOIN a.slot s WHERE a.petId = :petId AND " + OCCUPIES_TIME)
    long countOccupyingForPet(@Param("petId") UUID petId, @Param("date") LocalDate date,
                              @Param("time") LocalTime time);

    // Lịch đang chờ xử lý, sắp theo giờ khám tăng dần
    @Query("SELECT a FROM Appointment a LEFT JOIN a.slot s WHERE a.status IN :statuses " +
            "ORDER BY COALESCE(s.date, a.preferredDate), COALESCE(s.startTime, a.preferredTime), a.createdAt")
    List<Appointment> findAwaiting(@Param("statuses") Collection<AppointmentStatus> statuses);

    // Khoá dòng lịch tới hết transaction, tránh hai admin xếp cùng lúc
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") UUID id);

    long countByCustomerUserIdAndStatusIn(UUID customerUserId, Collection<AppointmentStatus> statuses);

    // Khoá advisory theo khoá số tới hết transaction để các yêu cầu cùng khung giờ chạy tuần tự
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(:key) AS text)", nativeQuery = true)
    String advisoryLock(@Param("key") long key);
}
