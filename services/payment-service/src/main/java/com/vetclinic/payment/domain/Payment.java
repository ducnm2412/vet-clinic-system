package com.vetclinic.payment.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Mỗi bệnh án chỉ có tối đa một khoản thu
    @Column(name = "medical_record_id", nullable = false, unique = true)
    private UUID medicalRecordId;

    @Column(name = "appointment_id", nullable = false)
    private UUID appointmentId;

    @Column(name = "customer_user_id", nullable = false)
    private UUID customerUserId;

    // Số tiền, null khi mới tạo và chờ nhân viên nhập
    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    // Tên dịch vụ và tiền dịch vụ; tổng tiền gồm dịch vụ cộng thuốc
    @Column(name = "service_name", length = 120)
    private String serviceName;

    @Column(name = "service_amount", precision = 12, scale = 2)
    private BigDecimal serviceAmount;

    // Phương thức thanh toán, null cho tới khi thanh toán
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PaymentStatus status = PaymentStatus.PENDING_AMOUNT;

    @Column(name = "paid_at")
    private Instant paidAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<PaymentItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
