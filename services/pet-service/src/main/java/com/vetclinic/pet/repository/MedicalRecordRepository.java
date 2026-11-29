package com.vetclinic.pet.repository;

import com.vetclinic.pet.domain.MedicalRecord;
import com.vetclinic.pet.domain.PrescriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, UUID> {

    Optional<MedicalRecord> findByAppointmentId(UUID appointmentId);

    // Lịch sử khám của một thú cưng, mới nhất trước
    List<MedicalRecord> findByPetIdOrderByCreatedAtDesc(UUID petId);

    // Đơn thuốc theo trạng thái, cũ nhất trước, dùng cho hàng đợi quầy
    List<MedicalRecord> findByStatusOrderByCreatedAtAsc(PrescriptionStatus status);

    // Đơn thuốc chưa xong của một bác sĩ theo các trạng thái cho trước
    List<MedicalRecord> findByDoctorUserIdAndStatusInOrderByCreatedAtAsc(UUID doctorUserId,
                                                                        Collection<PrescriptionStatus> statuses);

    boolean existsByPetId(UUID petId);
}
