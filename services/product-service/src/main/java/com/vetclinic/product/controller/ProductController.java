package com.vetclinic.product.controller;

import com.vetclinic.product.dto.PageResponse;
import com.vetclinic.product.dto.ProductRequest;
import com.vetclinic.product.dto.ProductResponse;
import com.vetclinic.product.dto.StockAdjustmentRequest;
import com.vetclinic.product.dto.StockDeductionRequest;
import com.vetclinic.product.dto.StockDeductionResponse;
import com.vetclinic.product.dto.StockMovementResponse;
import com.vetclinic.product.security.jwt.AuthenticatedUser;
import com.vetclinic.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

// API sản phẩm và tồn kho
@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    // Tìm kiếm sản phẩm công khai

    @GetMapping
    public PageResponse<ProductResponse> search(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            // Mặc định chỉ trả hàng đang bán
            @RequestParam(defaultValue = "true") boolean activeOnly,
            // Chỉ lấy hàng đã ẩn, dành cho STAFF và ADMIN
            @RequestParam(defaultValue = "false") boolean hiddenOnly,
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication) {
        // Chỉ người quản lý kho mới được xem hàng đã ẩn
        boolean manager = canSeeInactive(authentication);
        boolean effectiveActiveOnly = activeOnly || !manager;
        boolean effectiveHiddenOnly = hiddenOnly && manager && !effectiveActiveOnly;
        return productService.search(categoryId, keyword, minPrice, maxPrice, effectiveActiveOnly,
                effectiveHiddenOnly, pageable);
    }

    // Kiểm tra người dùng có phải STAFF hoặc ADMIN
    private static boolean canSeeInactive(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_STAFF") || a.equals("ROLE_ADMIN"));
    }

    // Danh sách hàng sắp hết, khai trước route có id

    @GetMapping("/low-stock")
    public List<ProductResponse> lowStock() {
        return productService.listLowStock();
    }

    // Xem chi tiết sản phẩm, hàng đã ẩn trả 404 với người ngoài
    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable UUID id, Authentication authentication) {
        return productService.getById(id, canSeeInactive(authentication));
    }

    @GetMapping("/{id}/stock-movements")
    public List<StockMovementResponse> stockMovements(@PathVariable UUID id) {
        return productService.listMovements(id);
    }

    @PostMapping("/{id}/stock")
    public ProductResponse adjustStock(@PathVariable UUID id,
                                       @Valid @RequestBody StockAdjustmentRequest request,
                                       Authentication authentication) {
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        return productService.adjustStock(id, request, principal.userId());
    }

    // Trừ kho cho cả đơn khi nhân viên xác nhận, thiếu hàng trả 409
    @PostMapping("/stock/deduct")
    public StockDeductionResponse deductForOrder(@Valid @RequestBody StockDeductionRequest request) {
        List<ProductService.OrderLine> lines = request.lines().stream()
                .map(l -> new ProductService.OrderLine(l.productId(), l.quantity()))
                .toList();
        return new StockDeductionResponse(request.orderId(),
                productService.applyOrderSale(request.orderId(), lines));
    }

    // Tạo sản phẩm mới

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return productService.create(request);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    // Ẩn sản phẩm thay vì xoá để giữ lịch sử kho

    @PutMapping("/{id}/hide")
    public ProductResponse hide(@PathVariable UUID id) {
        return productService.setActive(id, false);
    }

    @PutMapping("/{id}/unhide")
    public ProductResponse unhide(@PathVariable UUID id) {
        return productService.setActive(id, true);
    }
}
