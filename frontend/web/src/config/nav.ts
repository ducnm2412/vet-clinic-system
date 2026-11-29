import type { Role } from "@/types";
import {
  Boxes,
  CalendarClock,
  CalendarDays,
  CalendarPlus,
  ClipboardPlus,
  ClipboardList,
  Clock,
  Contact,
  CreditCard,
  FileStack,
  LayoutDashboard,
  PackageSearch,
  PawPrint,
  Pill,
  Syringe,
  Receipt,
  ReceiptText,
  Stethoscope,
  UserRound,
  Users,
} from "lucide-react";
import type { LucideIcon } from "lucide-react";

export interface NavItem {
  href: string;
  label: string;
  icon: LucideIcon;
  // Đánh dấu màn hình chưa có API
  pending?: boolean;
}

export interface NavSection {
  // Tiêu đề nhóm menu, không bắt buộc
  title?: string;
  items: NavItem[];
}

// Menu theo từng vai trò
export const NAV: Record<Role, NavSection[]> = {
  ADMIN: [
    { items: [{ href: "/admin", label: "Tổng quan", icon: LayoutDashboard }] },
    {
      title: "Con người",
      items: [
        { href: "/admin/users", label: "Tài khoản", icon: Users },
        { href: "/admin/doctors", label: "Bác sĩ", icon: Stethoscope },
        { href: "/admin/staff", label: "Nhân viên", icon: Contact },
        { href: "/admin/customers", label: "Khách hàng", icon: UserRound },
        { href: "/admin/shifts", label: "Lịch làm việc", icon: CalendarClock },
        { href: "/admin/attendance", label: "Chấm công", icon: Clock },
      ],
    },
    {
      title: "Khám chữa",
      items: [
        { href: "/admin/appointments", label: "Lịch khám", icon: CalendarDays },
        { href: "/admin/services", label: "Dịch vụ", icon: Syringe },
        { href: "/admin/medications", label: "Danh mục thuốc", icon: Pill },
        { href: "/admin/pets", label: "Thú cưng", icon: PawPrint },
      ],
    },
    {
      title: "Kinh doanh",
      items: [
        { href: "/admin/products", label: "Sản phẩm", icon: PackageSearch },
        { href: "/admin/inventory", label: "Tồn kho", icon: Boxes },
        { href: "/admin/orders", label: "Đơn hàng", icon: Receipt },
        { href: "/admin/reports", label: "Báo cáo", icon: ClipboardList },
      ],
    },
  ],

  DOCTOR: [
    { items: [{ href: "/doctor", label: "Hôm nay", icon: LayoutDashboard }] },
    {
      items: [
        { href: "/doctor/appointments", label: "Lịch khám", icon: CalendarDays },
        { href: "/doctor/pets", label: "Thú cưng", icon: PawPrint },
        { href: "/doctor/records", label: "Bệnh án", icon: ClipboardPlus },
        { href: "/doctor/templates", label: "Đơn mẫu", icon: FileStack },
      ],
    },
    {
      title: "Cá nhân",
      items: [
        { href: "/doctor/schedule", label: "Lịch làm của tôi", icon: CalendarClock },
        { href: "/doctor/attendance", label: "Chấm công", icon: Clock },
        { href: "/doctor/profile", label: "Hồ sơ", icon: UserRound },
      ],
    },
  ],

  STAFF: [
    { items: [{ href: "/staff", label: "Tổng quan", icon: LayoutDashboard }] },
    {
      title: "Quầy",
      items: [
        { href: "/staff/appointments", label: "Lịch khám", icon: CalendarDays },
        { href: "/staff/walk-in", label: "Đặt lịch tại quầy", icon: CalendarPlus },
        { href: "/staff/counter", label: "Hoá đơn tại quầy", icon: ReceiptText },
        { href: "/staff/payments", label: "Thu tiền thuốc", icon: CreditCard },
        { href: "/staff/orders", label: "Đơn hàng", icon: Receipt },
      ],
    },
    {
      title: "Kho",
      items: [{ href: "/staff/inventory", label: "Tồn kho", icon: Boxes }],
    },
    {
      title: "Cá nhân",
      items: [
        { href: "/staff/schedule", label: "Lịch làm của tôi", icon: CalendarClock },
        { href: "/staff/attendance", label: "Chấm công", icon: Clock },
        { href: "/staff/profile", label: "Hồ sơ", icon: UserRound },
      ],
    },
  ],

  // Khách hàng không dùng menu dashboard
  CUSTOMER: [],
};

// Trang đầu tiên sau khi đăng nhập theo vai trò
export function homeFor(roles: Role[]): string {
  if (roles.includes("ADMIN")) return "/admin";
  if (roles.includes("DOCTOR")) return "/doctor";
  if (roles.includes("STAFF")) return "/staff";
  // Khách hàng về trang chủ
  return "/";
}

// Các vai trò được vào từng nhánh đường dẫn dashboard
export const ROLE_PREFIX: Record<string, Role[]> = {
  "/admin": ["ADMIN"],
  "/doctor": ["DOCTOR"],
  "/staff": ["STAFF", "ADMIN"],
};

// Kiểm tra đường dẫn next có hợp với vai trò không
export function isNextAllowedForRoles(next: string, roles: Role[]): boolean {
  const prefix = Object.keys(ROLE_PREFIX).find((p) => next === p || next.startsWith(`${p}/`));
  if (!prefix) return true;
  return roles.some((r) => ROLE_PREFIX[prefix].includes(r));
}
