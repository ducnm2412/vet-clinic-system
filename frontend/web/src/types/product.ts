export interface Category {
  id: string;
  name: string;
  slug: string;
  description: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CategoryRequest {
  name: string;
  // Đường dẫn ngắn của danh mục
  slug: string;
  description?: string;
}

export interface Product {
  id: string;
  categoryId: string;
  categoryName: string;
  sku: string;
  name: string;
  description: string | null;
  price: number;
  unit: string;
  imageUrl: string | null;
  stockQuantity: number;
  lowStockThreshold: number | null;
  lowStock: boolean;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ProductRequest {
  categoryId: string;
  sku: string;
  name: string;
  description?: string;
  price: number;
  unit: string;
  imageUrl?: string;
  // Tồn kho ban đầu khi tạo mới
  initialStock?: number;
  lowStockThreshold?: number;
  active?: boolean;
}

export type StockMovementType = "IMPORT" | "ADJUSTMENT" | "SALE" | "RETURN";

export interface StockMovement {
  id: string;
  productId: string;
  type: StockMovementType;
  quantityChange: number;
  quantityAfter: number;
  note: string | null;
  // Mã đơn hàng gây ra biến động
  referenceId: string | null;
  createdBy: string | null;
  createdAt: string;
}

export interface StockAdjustmentRequest {
  // Chỉ cho nhập kho hoặc điều chỉnh
  type: Extract<StockMovementType, "IMPORT" | "ADJUSTMENT">;
  // Số lượng thay đổi, có thể âm
  quantityChange: number;
  note?: string;
}

export interface ProductFilter {
  keyword?: string;
  // Lọc sản phẩm theo trạng thái hiện hoặc ẩn
  visibility?: "active" | "all" | "hidden";
  categoryId?: string;
  minPrice?: number;
  maxPrice?: number;
  page?: number;
  size?: number;
  // Sắp xếp dạng trường,chiều
  sort?: string;
}

// Trạng thái tồn kho của sản phẩm
export type StockStatus = "IN_STOCK" | "LOW_STOCK" | "OUT_OF_STOCK";

export function stockStatusOf(p: Product): StockStatus {
  if (p.stockQuantity <= 0) return "OUT_OF_STOCK";
  return p.lowStock ? "LOW_STOCK" : "IN_STOCK";
}
