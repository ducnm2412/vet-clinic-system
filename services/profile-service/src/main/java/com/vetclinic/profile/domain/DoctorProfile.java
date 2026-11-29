package com.vetclinic.profile.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "doctor_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Id tài khoản bên auth-service, khác DB nên không có khóa ngoại
    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    // Họ tên bác sĩ, sao chép từ sự kiện tạo tài khoản bên auth-service
    @Column(name = "full_name", length = 200)
    private String fullName;

    @Column(nullable = false)
    private String specialty;

    @Column(length = 20)
    private String phone;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(name = "years_of_experience")
    private Integer yearsOfExperience;

    @Column(name = "photo_version", nullable = false)
    @Builder.Default
    private int photoVersion = 0;

    // URL ảnh trên Cloudinary, null nếu chưa có ảnh trên Cloudinary
    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @OneToMany(mappedBy = "doctorProfile", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DoctorLicense> licenses = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
