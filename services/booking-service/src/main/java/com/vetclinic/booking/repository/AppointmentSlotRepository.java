package com.vetclinic.booking.repository;

import com.vetclinic.booking.domain.AppointmentSlot;
import com.vetclinic.booking.domain.SlotStatus;
import com.vetclinic.booking.dto.AvailableTimeResponse;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public interface AppointmentSlotRepository extends JpaRepository<AppointmentSlot, UUID> {

    // Khoá slot trống khi đọc để tránh đặt trùng, sắp theo mã bác sĩ cho ổn định
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM AppointmentSlot s WHERE s.date = :date AND s.startTime = :time AND s.status = 'AVAILABLE' " +
            "ORDER BY s.doctorUserId")
    List<AppointmentSlot> findAvailableForUpdate(@Param("date") LocalDate date, @Param("time") LocalTime time);

    // Đổi trạng thái hàng loạt slot từ hôm nay của một bác sĩ, trả số slot đã đổi
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AppointmentSlot s SET s.status = :to WHERE s.doctorUserId = :doctorUserId " +
            "AND s.status = :from AND s.date >= :fromDate")
    int changeFutureSlotStatus(@Param("doctorUserId") UUID doctorUserId, @Param("from") SlotStatus from,
                               @Param("to") SlotStatus to, @Param("fromDate") LocalDate fromDate);

    List<AppointmentSlot> findByDoctorUserIdAndDate(UUID doctorUserId, LocalDate date);

    boolean existsByDoctorUserIdAndDateAndStartTime(UUID doctorUserId, LocalDate date, LocalTime startTime);

    // Tìm các ngày sau ngày cho trước còn slot trống đúng khung giờ
    @Query("SELECT DISTINCT s.date FROM AppointmentSlot s " +
            "WHERE s.startTime = :time AND s.status = com.vetclinic.booking.domain.SlotStatus.AVAILABLE " +
            "AND s.date > :afterDate ORDER BY s.date ASC")
    List<LocalDate> findNextAvailableDatesForTime(@Param("time") LocalTime time, @Param("afterDate") LocalDate afterDate);

    @Query("SELECT new com.vetclinic.booking.dto.AvailableTimeResponse(s.startTime, s.endTime, COUNT(s)) " +
            "FROM AppointmentSlot s " +
            "WHERE s.date = :date AND s.status = com.vetclinic.booking.domain.SlotStatus.AVAILABLE " +
            "GROUP BY s.startTime, s.endTime " +
            "ORDER BY s.startTime")
    List<AvailableTimeResponse> countAvailableByDate(@Param("date") LocalDate date);
}
