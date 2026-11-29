import type { ApiErrorBody } from "@/types";

// Gọi API qua /api của Next để tránh CORS
const BASE = process.env.NEXT_PUBLIC_API_BASE_URL ?? "/api";

// Access token chỉ giữ trong bộ nhớ, không lưu localStorage
let accessToken: string | null = null;

export function getToken(): string | null {
  return accessToken;
}

export function setToken(token: string | null) {
  accessToken = token;
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly fieldErrors?: Record<string, string>,
    readonly body?: unknown,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

// Sự kiện phát ra khi phiên hết hạn
export const SESSION_EXPIRED_EVENT = "vetclinic:session-expired";

// Sự kiện phát ra khi làm mới phiên thành công
export const SESSION_REFRESHED_EVENT = "vetclinic:session-refreshed";

function announceSessionExpired() {
  if (typeof window === "undefined") return;
  window.dispatchEvent(new CustomEvent(SESSION_EXPIRED_EVENT));
}

interface RequestOptions extends RequestInit {
  // Endpoint công khai, không gửi token
  publicRoute?: boolean;
  // Đọc kết quả dạng nhị phân
  asBlob?: boolean;
}

// Làm mới phiên ngầm, gộp các lượt gọi đồng thời thành một
let refreshing: Promise<boolean> | null = null;

export function refreshSession(): Promise<boolean> {
  if (refreshing) return refreshing;

  refreshing = (async () => {
    // MOCK-TẠM: khôi phục phiên demo từ sessionStorage
    const { restoreMockToken } = await import("./mock-auth");
    const demo = restoreMockToken();
    if (demo) {
      setToken(demo);
      return true;
    }
    try {
      const res = await fetch(`${BASE}/auth/refresh`, { method: "POST" });
      if (!res.ok) {
        setToken(null);
        return false;
      }
      const body = (await res.json()) as { accessToken: string };
      setToken(body.accessToken);
      if (typeof window !== "undefined") {
        window.dispatchEvent(new CustomEvent(SESSION_REFRESHED_EVENT));
      }
      return true;
    } catch {
      return false;
    }
  })().finally(() => {
    refreshing = null;
  });

  return refreshing;
}

export async function request<T>(
  path: string,
  options: RequestOptions = {},
  retried = false,
): Promise<T> {
  const { publicRoute = false, asBlob = false, ...init } = options;

  const headers = new Headers(init.headers);
  // Để trình duyệt tự đặt Content-Type cho FormData
  if (init.body && !headers.has("Content-Type") && !(init.body instanceof FormData)) {
    headers.set("Content-Type", "application/json");
  }
  // Nhớ token đã gửi để xử lý khi gặp 401
  const sentToken = publicRoute ? null : getToken();
  if (sentToken) headers.set("Authorization", `Bearer ${sentToken}`);

  let res: Response;
  try {
    res = await fetch(`${BASE}${path}`, { ...init, headers });
  } catch {
    throw new ApiError(0, "Không kết nối được máy chủ. Kiểm tra hệ thống đã chạy chưa.");
  }

  if (res.status === 204) return undefined as T;
  if (asBlob && res.ok) return (await res.blob()) as T;

  const text = await res.text();
  const body: unknown = text ? safeParse(text) : null;

  if (!res.ok) {
    if (res.status === 401 && !publicRoute && getToken()) {
      // Token đã được làm mới thì chỉ gửi lại, không làm mới thêm
      if (!retried) {
        const tokenChanged = getToken() !== sentToken;
        if (tokenChanged || (await refreshSession())) {
          return request<T>(path, options, true);
        }
      }
      setToken(null);
      announceSessionExpired();
    }
    const err = (body ?? {}) as Partial<ApiErrorBody>;
    throw new ApiError(res.status, err.message || fallbackMessage(res.status), err.fieldErrors, body);
  }

  return body as T;
}

function fallbackMessage(status: number): string {
  switch (status) {
    case 401:
      return "Phiên đăng nhập đã hết hạn. Đăng nhập lại để tiếp tục.";
    case 403:
      return "Tài khoản của bạn không có quyền thực hiện thao tác này.";
    case 404:
      return "Không tìm thấy dữ liệu.";
    case 409:
      return "Thao tác không hợp lệ ở trạng thái hiện tại.";
    // Gateway vừa khởi động lại trả 503 trong ít giây
    case 503:
      return "Dịch vụ đang khởi động. Thử lại sau vài giây.";
    default:
      return `Yêu cầu thất bại (HTTP ${status}).`;
  }
}

function safeParse(text: string): unknown {
  try {
    return JSON.parse(text);
  } catch {
    return { message: text };
  }
}

const json = (body: unknown) => (body === undefined ? undefined : JSON.stringify(body));

export const http = {
  get: <T>(path: string, publicRoute = false) => request<T>(path, { method: "GET", publicRoute }),
  post: <T>(path: string, body?: unknown, publicRoute = false) =>
    request<T>(path, { method: "POST", body: json(body), publicRoute }),
  put: <T>(path: string, body?: unknown) => request<T>(path, { method: "PUT", body: json(body) }),
  del: <T>(path: string) => request<T>(path, { method: "DELETE" }),
  // Tải file lên dạng multipart
  postForm: <T>(path: string, form: FormData) => request<T>(path, { method: "POST", body: form }),
  // Tải ảnh kèm token
  getBlob: (path: string) => request<Blob>(path, { method: "GET", asBlob: true }),
};

// Địa chỉ đầy đủ tới một path của API
export function apiUrl(path: string): string {
  // URL đầy đủ thì trả nguyên
  if (isAbsoluteUrl(path)) return path;
  return `${BASE}${path}`;
}

// Kiểm tra URL đầy đủ
export function isAbsoluteUrl(path: string): boolean {
  return /^https?:\/\//i.test(path);
}

// Ghép query string, bỏ giá trị rỗng
export function qs(params: Record<string, string | number | boolean | undefined | null>): string {
  const sp = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v === undefined || v === null || v === "") continue;
    sp.set(k, String(v));
  }
  const s = sp.toString();
  return s ? `?${s}` : "";
}
