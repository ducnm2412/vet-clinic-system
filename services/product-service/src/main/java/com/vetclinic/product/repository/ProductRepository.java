package com.vetclinic.product.repository;

import com.vetclinic.product.domain.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    // Đọc sản phẩm kèm khoá dòng, dùng cho mọi thao tác đổi tồn kho
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") UUID id);

    boolean existsBySku(String sku);

    Optional<Product> findBySku(String sku);

    boolean existsByCategoryId(UUID categoryId);

    // Tìm kiếm sản phẩm có lọc, tham số null thì bỏ qua tiêu chí đó
    @Query("""
            select p from Product p
            where (:categoryId is null or p.category.id = :categoryId)
              and lower(p.name) like lower(concat('%', :keyword, '%'))
              and (:minPrice is null or p.price >= :minPrice)
              and (:maxPrice is null or p.price <= :maxPrice)
              and (:activeOnly = false or p.active = true)
              and (:hiddenOnly = false or p.active = false)
            """)
    Page<Product> search(@Param("categoryId") UUID categoryId,
                         @Param("keyword") String keyword,
                         @Param("minPrice") BigDecimal minPrice,
                         @Param("maxPrice") BigDecimal maxPrice,
                         @Param("activeOnly") boolean activeOnly,
                         @Param("hiddenOnly") boolean hiddenOnly,
                         Pageable pageable);

    // Danh sách sản phẩm sắp hết hàng
    @Query("select p from Product p where p.stockQuantity <= p.lowStockThreshold order by p.stockQuantity asc")
    List<Product> findLowStock();
}
