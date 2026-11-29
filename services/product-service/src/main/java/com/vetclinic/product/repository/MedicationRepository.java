package com.vetclinic.product.repository;

import com.vetclinic.product.domain.Medication;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicationRepository extends JpaRepository<Medication, UUID> {

    boolean existsBySearchName(String searchName);

    Optional<Medication> findBySearchName(String searchName);

    boolean existsBySearchNameAndIdNot(String searchName, UUID id);

    // Tìm thuốc theo tên bỏ dấu, khớp đầu tên xếp trước
    @Query("""
            select m from Medication m
            where (:includeInactive = true or m.active = true)
              and m.searchName like concat('%', :q, '%') escape '\\'
            order by case when m.searchName like concat(:q, '%') escape '\\' then 0 else 1 end, m.searchName
            """)
    List<Medication> search(@Param("q") String normalizedQuery,
                            @Param("includeInactive") boolean includeInactive,
                            Pageable pageable);

    // Đọc thuốc kèm khoá dòng để đổi tồn kho
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Medication m where m.id = :id")
    Optional<Medication> findByIdForUpdate(@Param("id") UUID id);

    // Danh sách thuốc cho màn kho, có thể chỉ lấy thuốc sắp hết
    @Query("""
            select m from Medication m
            where (:includeInactive = true or m.active = true)
              and m.searchName like concat('%', :q, '%') escape '\\'
              and (:lowOnly = false or (m.active = true and m.stockQuantity <= m.lowStockThreshold))
            order by case when m.searchName like concat(:q, '%') escape '\\' then 0 else 1 end, m.searchName
            """)
    List<Medication> inventory(@Param("q") String normalizedQuery,
                               @Param("includeInactive") boolean includeInactive,
                               @Param("lowOnly") boolean lowOnly,
                               Pageable pageable);
}
