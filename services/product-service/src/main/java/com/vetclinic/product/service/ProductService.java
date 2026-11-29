package com.vetclinic.product.service;

import com.vetclinic.product.domain.Category;
import com.vetclinic.product.domain.Product;
import com.vetclinic.product.domain.StockMovement;
import com.vetclinic.product.domain.StockMovementType;
import com.vetclinic.product.dto.PageResponse;
import com.vetclinic.product.dto.ProductRequest;
import com.vetclinic.product.dto.ProductResponse;
import com.vetclinic.product.dto.StockAdjustmentRequest;
import com.vetclinic.product.dto.StockMovementResponse;
import com.vetclinic.product.exception.DuplicateResourceException;
import com.vetclinic.product.exception.InsufficientStockException;
import com.vetclinic.product.exception.ResourceNotFoundException;
import com.vetclinic.product.repository.CategoryRepository;
import com.vetclinic.product.repository.ProductRepository;
import com.vetclinic.product.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

// Quản lý sản phẩm và tồn kho
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final StockMovementRepository stockMovementRepository;

    // Tra cứu sản phẩm

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(UUID categoryId, String keyword, BigDecimal minPrice,
                                                BigDecimal maxPrice, boolean activeOnly, boolean hiddenOnly,
                                                Pageable pageable) {
        // Không lọc theo tên thì dùng chuỗi rỗng thay vì null
        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? "" : keyword.trim();

        Page<ProductResponse> page = productRepository
                .search(categoryId, normalizedKeyword, minPrice, maxPrice, activeOnly, hiddenOnly, pageable)
                .map(this::toResponse);

        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id) {
        return getById(id, true);
    }

    // Lấy sản phẩm theo id, hàng đã ẩn trả 404 với người ngoài
    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id, boolean includeInactive) {
        Product product = findOrThrow(id);
        if (!includeInactive && !Boolean.TRUE.equals(product.getActive())) {
            throw new ResourceNotFoundException("Product not found: " + id);
        }
        return toResponse(product);
    }

    // Quản lý sản phẩm

    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsBySku(request.sku())) {
            throw new DuplicateResourceException("Product SKU already exists: " + request.sku());
        }

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.categoryId()));

        int initialStock = request.initialStock() == null ? 0 : request.initialStock();

        Product product = Product.builder()
                .category(category)
                .sku(request.sku())
                .name(request.name())
                .description(request.description())
                .price(request.price())
                .unit(request.unit())
                .imageUrl(request.imageUrl())
                .stockQuantity(initialStock)
                .lowStockThreshold(request.lowStockThreshold() == null ? 0 : request.lowStockThreshold())
                .active(request.active() == null || request.active())
                .build();

        // Flush ngay để có thời gian tạo trong response
        productRepository.saveAndFlush(product);

        // Ghi vết tồn kho ban đầu vào lịch sử
        if (initialStock > 0) {
            recordMovement(product, StockMovementType.IMPORT, initialStock, "Tồn kho khởi tạo", null, null);
        }

        return toResponse(product);
    }

    @Transactional
    public ProductResponse update(UUID id, ProductRequest request) {
        Product product = findOrThrow(id);

        if (!product.getSku().equals(request.sku()) && productRepository.existsBySku(request.sku())) {
            throw new DuplicateResourceException("Product SKU already exists: " + request.sku());
        }

        if (!product.getCategory().getId().equals(request.categoryId())) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.categoryId()));
            product.setCategory(category);
        }

        product.setSku(request.sku());
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setUnit(request.unit());
        product.setImageUrl(request.imageUrl());
        if (request.lowStockThreshold() != null) {
            product.setLowStockThreshold(request.lowStockThreshold());
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }
        // Không đổi tồn kho khi cập nhật sản phẩm

        return toResponse(product);
    }

    // Ẩn hoặc hiện sản phẩm, không xoá
    @Transactional
    public ProductResponse setActive(UUID id, boolean active) {
        Product product = findOrThrow(id);
        product.setActive(active);
        log.info("{} sản phẩm {} ({})", active ? "Bán lại" : "Ẩn", product.getName(), id);
        return toResponse(productRepository.saveAndFlush(product));
    }

    // Tồn kho

    @Transactional
    public ProductResponse adjustStock(UUID productId, StockAdjustmentRequest request, UUID actorUserId) {
        Product product = findForUpdateOrThrow(productId);

        int after = product.getStockQuantity() + request.quantityChange();
        if (after < 0) {
            throw new InsufficientStockException(productId, product.getStockQuantity(), -request.quantityChange());
        }

        product.setStockQuantity(after);
        recordMovement(product, request.type(), request.quantityChange(), request.note(), null, actorUserId);

        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listLowStock() {
        return productRepository.findLowStock().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<StockMovementResponse> listMovements(UUID productId) {
        findOrThrow(productId);

        return stockMovementRepository.findByProductIdOrderByCreatedAtDesc(productId).stream()
                .map(m -> new StockMovementResponse(m.getId(), productId, m.getType(), m.getQuantityChange(),
                        m.getQuantityAfter(), m.getNote(), m.getReferenceId(), m.getCreatedBy(), m.getCreatedAt()))
                .toList();
    }

    // Trừ kho theo sự kiện đơn hàng

    // Trừ kho một dòng hàng, trả false nếu đã xử lý rồi
    @Transactional
    public boolean applySale(UUID productId, int quantity, UUID orderId) {
        if (stockMovementRepository.existsByProductIdAndReferenceIdAndType(
                productId, orderId, StockMovementType.SALE)) {
            log.info("Bỏ qua sự kiện trùng: order={} product={} đã trừ kho trước đó", orderId, productId);
            return false;
        }

        Product product = findForUpdateOrThrow(productId);

        int after = product.getStockQuantity() - quantity;
        if (after < 0) {
            throw new InsufficientStockException(product.getName(), product.getUnit(),
                    product.getStockQuantity(), quantity);
        }

        product.setStockQuantity(after);
        recordMovement(product, StockMovementType.SALE, -quantity, "Trừ kho theo đơn hàng", orderId, null);

        return true;
    }

    // Hoàn kho một dòng hàng khi đơn bị huỷ
    @Transactional
    public boolean applyReturn(UUID productId, int quantity, UUID orderId) {
        if (stockMovementRepository.existsByProductIdAndReferenceIdAndType(
                productId, orderId, StockMovementType.RETURN)) {
            log.info("Bỏ qua sự kiện trùng: order={} product={} đã hoàn kho trước đó", orderId, productId);
            return false;
        }

        Product product = findForUpdateOrThrow(productId);
        product.setStockQuantity(product.getStockQuantity() + quantity);
        recordMovement(product, StockMovementType.RETURN, quantity, "Hoàn kho do huỷ đơn", orderId, null);

        return true;
    }

    // Trừ kho cả đơn, thiếu một món thì không trừ gì
    @Transactional
    public int applyOrderSale(UUID orderId, List<OrderLine> lines) {
        // Xử lý theo thứ tự productId để tránh deadlock
        List<OrderLine> ordered = lines.stream()
                .sorted(Comparator.comparing(line -> line.productId().toString()))
                .toList();

        int applied = 0;
        for (OrderLine line : ordered) {
            if (applySale(line.productId(), line.quantity(), orderId)) {
                applied++;
            }
        }
        return applied;
    }

    // Một dòng hàng cần trừ kho
    public record OrderLine(UUID productId, int quantity) {
    }

    // Hàm nội bộ

    // Đọc sản phẩm kèm khoá dòng để đổi tồn kho
    private Product findForUpdateOrThrow(UUID id) {
        return productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    private void recordMovement(Product product, StockMovementType type, int change,
                                String note, UUID referenceId, UUID actorUserId) {
        stockMovementRepository.save(StockMovement.builder()
                .product(product)
                .type(type)
                .quantityChange(change)
                .quantityAfter(product.getStockQuantity())
                .note(note)
                .referenceId(referenceId)
                .createdBy(actorUserId)
                .build());
    }

    private Product findOrThrow(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    private ProductResponse toResponse(Product p) {
        return new ProductResponse(
                p.getId(),
                p.getCategory().getId(),
                p.getCategory().getName(),
                p.getSku(),
                p.getName(),
                p.getDescription(),
                p.getPrice(),
                p.getUnit(),
                p.getImageUrl(),
                p.getStockQuantity(),
                p.getLowStockThreshold(),
                p.getStockQuantity() <= p.getLowStockThreshold(),
                p.getActive(),
                p.getCreatedAt(),
                p.getUpdatedAt());
    }
}
