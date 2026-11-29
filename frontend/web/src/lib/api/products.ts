import { http, qs } from "./client";
import { mockCategories, mockProductPage, mockProducts, withMock } from "./mock-data"; // MOCK-TẠM
import type {
  Category,
  CategoryRequest,
  PageResponse,
  Product,
  ProductFilter,
  ProductRequest,
  StockAdjustmentRequest,
  StockMovement,
} from "@/types";

export const productApi = {
  // Tìm sản phẩm công khai
  search: (filter: ProductFilter = {}) =>
    withMock(http.get<PageResponse<Product>>(
      `/products${qs({
        keyword: filter.keyword,
        categoryId: filter.categoryId,
        minPrice: filter.minPrice,
        maxPrice: filter.maxPrice,
        page: filter.page ?? 0,
        size: filter.size ?? 20,
        sort: filter.sort,
        activeOnly: filter.visibility && filter.visibility !== "active" ? false : undefined,
        hiddenOnly: filter.visibility === "hidden" ? true : undefined,
      })}`,
      // Trang quản lý thì gửi kèm token
      !filter.visibility,
    ), () => mockProductPage(filter)), // MOCK-TẠM

  // Tìm sản phẩm cho quầy, chỉ dùng dữ liệu thật
  searchLive: (filter: ProductFilter = {}) =>
    http.get<PageResponse<Product>>(
      `/products${qs({ keyword: filter.keyword, page: filter.page ?? 0, size: filter.size ?? 20 })}`,
      true,
    ),

  // Lấy một sản phẩm thật theo id
  byIdLive: (id: string) => http.get<Product>(`/products/${id}`, true),

  byId: (id: string) => withMock(http.get<Product>(`/products/${id}`, true), () => mockProducts.find((x) => x.id === id) ?? mockProducts[0]), // MOCK-TẠM

  create: (body: ProductRequest) => http.post<Product>("/products", body),
  update: (id: string, body: ProductRequest) => http.put<Product>(`/products/${id}`, body),
  // Ẩn sản phẩm thay vì xoá
  hide: (id: string) => http.put<Product>(`/products/${id}/hide`),
  unhide: (id: string) => http.put<Product>(`/products/${id}/unhide`),

  // Điều chỉnh tồn kho
  adjustStock: (id: string, body: StockAdjustmentRequest) =>
    http.post<Product>(`/products/${id}/stock`, body),

  stockMovements: (id: string) => http.get<StockMovement[]>(`/products/${id}/stock-movements`),

  lowStock: () => http.get<Product[]>("/products/low-stock"),
};

export const categoryApi = {
  list: () => withMock(http.get<Category[]>("/categories", true), () => mockCategories), // MOCK-TẠM
  byId: (id: string) => http.get<Category>(`/categories/${id}`, true),
  create: (body: CategoryRequest) => http.post<Category>("/categories", body),
  update: (id: string, body: CategoryRequest) => http.put<Category>(`/categories/${id}`, body),
  remove: (id: string) => http.del<void>(`/categories/${id}`),
};
