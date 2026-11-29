package com.vetclinic.product.repository;

import com.vetclinic.product.domain.StockMovement;
import com.vetclinic.product.domain.StockMovementType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

    List<StockMovement> findByProductIdOrderByCreatedAtDesc(UUID productId);

    // Kiểm tra sự kiện đơn hàng đã được ghi nhận chưa
    boolean existsByProductIdAndReferenceIdAndType(UUID productId, UUID referenceId, StockMovementType type);
}
