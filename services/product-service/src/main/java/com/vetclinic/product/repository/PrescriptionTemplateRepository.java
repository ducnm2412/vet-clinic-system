package com.vetclinic.product.repository;

import com.vetclinic.product.domain.PrescriptionTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PrescriptionTemplateRepository extends JpaRepository<PrescriptionTemplate, UUID> {

    boolean existsBySearchName(String searchName);

    boolean existsBySearchNameAndIdNot(String searchName, UUID id);

    // Tìm đơn mẫu theo tên bỏ dấu
    @Query("""
            select t from PrescriptionTemplate t
            where t.searchName like concat('%', :q, '%') escape '\\'
            order by t.searchName
            """)
    List<PrescriptionTemplate> search(@Param("q") String normalizedQuery);
}
