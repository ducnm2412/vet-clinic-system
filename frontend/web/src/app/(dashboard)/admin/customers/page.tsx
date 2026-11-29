"use client";

import { PageHeader } from "@/components/layout/DashboardShell";
import { UserTable } from "@/components/admin/UserTable";

// Trang danh sách khách hàng lấy từ tài khoản vai trò CUSTOMER
export default function Page() {
  return (
    <>
      <PageHeader title="Khách hàng" description="Khách đã đăng ký tài khoản trên website." />
      <UserTable role="CUSTOMER" title="Danh sách khách hàng" unitLabel="khách hàng" />
    </>
  );
}
