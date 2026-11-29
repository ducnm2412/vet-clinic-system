export type Role = "CUSTOMER" | "DOCTOR" | "STAFF" | "ADMIN";

// Trạng thái tài khoản người dùng
export type UserStatus = "ACTIVE" | "INACTIVE" | "LOCKED";

// Dữ liệu trả về khi lấy access token
export interface AccessTokenResponse {
  accessToken: string;
}

// Thông tin người dùng hiện tại
export interface CurrentUser {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  status: UserStatus;
  roles: Role[];
  createdAt: string;
}

export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  confirmPassword: string;
}

// Bộ lọc danh sách người dùng của admin
export interface UserFilters {
  role?: Role;
  status?: UserStatus;
  keyword?: string;
  page?: number;
  size?: number;
}

// Dữ liệu tạo tài khoản bác sĩ hoặc nhân viên
export interface CreateStaffAccountRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  role: Extract<Role, "DOCTOR" | "STAFF">;
}

// Dữ liệu trong JWT, chỉ dùng để hiển thị
export interface TokenClaims {
  sub?: string;
  userId?: string;
  roles?: Role[];
  exp?: number;
}

// Dữ liệu lễ tân tạo tài khoản khách tại quầy
export interface CreateCustomerAccountRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  phone?: string;
}
