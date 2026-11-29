package com.vetclinic.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "appointments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Slot của lịch, mỗi slot chỉ có một lịch chưa huỷ (partial unique index)
    // Để trống khi lịch còn chờ xếp bác sĩ, lúc đó dùng giờ khách mong muốn
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "slot_id")
    private AppointmentSlot slot;

    @Column(name = "preferred_date")
    private LocalDate preferredDate;

    @Column(name = "preferred_time")
    private LocalTime preferredTime;

    // Email khách và tên thú cưng lưu sẵn để báo khách khi admin xếp lịch
    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "pet_name")
    private String petName;

    // Giờ admin đề xuất khi không có bác sĩ rảnh đúng giờ khách chọn
    @Column(name = "proposed_date")
    private LocalDate proposedDate;

    @Column(name = "proposed_time")
    private LocalTime proposedTime;

    // Mã khách và mã thú cưng ở service khác nên không có khoá ngoại
    @Column(name = "customer_user_id", nullable = false)
    private UUID customerUserId;

    @Column(name = "pet_id", nullable = false)
    private UUID petId;

    // Dịch vụ khách chọn, có thể để trống
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private ClinicService service;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AppointmentStatus status = AppointmentStatus.PENDING;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Ngày khám: lấy theo slot nếu có, không thì ngày khách mong muốn
    public LocalDate effectiveDate() {
        return slot != null ? slot.getDate() : preferredDate;
    }

    public LocalTime effectiveStartTime() {
        return slot != null ? slot.getStartTime() : preferredTime;
    }

    public LocalTime effectiveEndTime() {
        return slot != null ? slot.getEndTime()
                : preferredTime == null ? null
                : preferredTime.plusMinutes(ClinicSchedule.SLOT_DURATION_MINUTES);
    }
}
