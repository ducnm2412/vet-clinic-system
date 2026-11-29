import { ApiError, http, qs, setToken } from "./client";
import { clearMockToken, mockLogin } from "./mock-auth"; // MOCK-TẠM
import type {
  AccessTokenResponse,
  PageResponse,
  UserFilters,
  CreateCustomerAccountRequest,
  CreateStaffAccountRequest,
  CurrentUser,
  RegisterRequest,
  Role,
  TokenClaims,
} from "@/types";

export const authApi = {
  async login(email: string, password: string): Promise<AccessTokenResponse> {
    // MOCK-TẠM: đăng nhập tài khoản demo khi chạy dev
    const demo = mockLogin(email, password);
    if (demo) {
      setToken(demo);
      return { accessToken: demo };
    }
    const res = await http.post<AccessTokenResponse>("/auth/login", { email, password }, true);
    setToken(res.accessToken);
    return res;
  },

  // Đăng nhập bằng idToken của Google
  async google(idToken: string): Promise<AccessTokenResponse> {
    const res = await http.post<AccessTokenResponse>("/auth/google", { idToken }, true);
    setToken(res.accessToken);
    return res;
  },

  // Đăng nhập bằng accessToken của Facebook
  async facebook(accessToken: string): Promise<AccessTokenResponse> {
    const res = await http.post<AccessTokenResponse>("/auth/facebook", { accessToken }, true);
    setToken(res.accessToken);
    return res;
  },

  // Xoá phiên ở máy rồi báo server thu hồi refresh token
  async logout(): Promise<void> {
    setToken(null);
    clearMockToken(); // MOCK-TẠM
    try {
      await http.post<void>("/auth/logout", undefined, true);
    } catch {
      // Server lỗi thì bỏ qua, refresh token tự hết hạn
    }
  },

  register: (body: RegisterRequest) =>
    http.post<{ message: string }>("/auth/register", body, true),

  verifyEmail: (token: string) =>
    http.get<{ message: string }>(`/auth/verify-email?token=${encodeURIComponent(token)}`, true),

  // Gửi email đặt lại mật khẩu
  forgotPassword: (email: string) =>
    http.post<{ message: string }>("/auth/forgot-password", { email }, true),

  resetPassword: (body: { token: string; newPassword: string; confirmPassword: string }) =>
    http.post<{ message: string }>("/auth/reset-password", body, true),

  // Đổi mật khẩu khi đang đăng nhập
  changePassword: (body: { currentPassword: string; newPassword: string; confirmPassword: string }) =>
    http.post<{ message: string }>("/auth/change-password", body),

  me: () => http.get<CurrentUser>("/auth/me"),

  // Admin tạo tài khoản bác sĩ hoặc nhân viên
  createStaffAccount: (body: CreateStaffAccountRequest) =>
    http.post<{ message: string }>("/admin/users", body),

  // Lễ tân mở tài khoản cho khách tại quầy
  createCustomerAccount: (body: CreateCustomerAccountRequest) =>
    http.post<CurrentUser>("/auth/customers", body),

  // Tìm tài khoản khách hàng
  searchCustomers: (keyword?: string) =>
    http.get<PageResponse<CurrentUser>>(`/auth/customers${qs({ keyword, size: 20 })}`),

  // Admin lấy danh sách tài khoản
  listUsers: (filters: UserFilters = {}) =>
    http.get<PageResponse<CurrentUser>>(`/admin/users${qs({ ...filters })}`),

  // Tìm một tài khoản theo id bằng cách duyệt danh sách
  async findUser(userId: string): Promise<CurrentUser> {
    for (let page = 0; ; page++) {
      const res = await http.get<PageResponse<CurrentUser>>(`/admin/users${qs({ page, size: 100 })}`);
      const hit = res.content.find((u) => u.id === userId);
      if (hit) return hit;
      if (page + 1 >= res.totalPages) throw new ApiError(404, "Không tìm thấy tài khoản");
    }
  },

  // Khoá tài khoản
  lockUser: (userId: string) => http.put<CurrentUser>(`/admin/users/${userId}/lock`),

  unlockUser: (userId: string) => http.put<CurrentUser>(`/admin/users/${userId}/unlock`),

  // Xoá hẳn tài khoản bác sĩ hoặc nhân viên
  deleteUser: (userId: string) => http.del<{ message: string }>(`/admin/users/${userId}`),
};

// Đọc payload JWT để hiển thị, không dùng để phân quyền
export function readToken(token: string | null): TokenClaims | null {
  if (!token) return null;
  const part = token.split(".")[1];
  if (!part) return null;
  try {
    const raw = atob(part.replace(/-/g, "+").replace(/_/g, "/"));
    // Giải mã UTF-8 để giữ đúng tiếng Việt
    const decoded = decodeURIComponent(
      Array.from(raw, (c) => `%${c.charCodeAt(0).toString(16).padStart(2, "0")}`).join(""),
    );
    return JSON.parse(decoded) as TokenClaims;
  } catch {
    return null;
  }
}

export const ROLE_LABEL: Record<Role, string> = {
  ADMIN: "Quản trị",
  DOCTOR: "Bác sĩ",
  STAFF: "Nhân viên",
  CUSTOMER: "Khách hàng",
};
