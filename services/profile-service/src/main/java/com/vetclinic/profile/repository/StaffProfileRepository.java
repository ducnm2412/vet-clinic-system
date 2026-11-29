package com.vetclinic.profile.repository;

import com.vetclinic.profile.domain.StaffProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffProfileRepository extends JpaRepository<StaffProfile, UUID> {

    Optional<StaffProfile> findByUserId(UUID userId);

    // Tìm hồ sơ còn ảnh trên đĩa nhưng chưa có URL Cloudinary
    List<StaffProfile> findByPhotoVersionGreaterThanAndPhotoUrlIsNull(int photoVersion);
}
