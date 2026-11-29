// Kiểu phân trang chung
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

// Cấu trúc lỗi chung của backend
export interface ApiErrorBody {
  timestamp: string;
  status: number;
  message: string;
  fieldErrors?: Record<string, string>;
}
