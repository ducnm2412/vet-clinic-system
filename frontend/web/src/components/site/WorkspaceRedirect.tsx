"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { homeFor } from "@/config/nav";
import { consumeInitialLoadAt } from "@/lib/initialPath";

// Đưa nhân viên nội bộ vào khu làm việc khi mở web lần đầu ở trang chủ
export function WorkspaceRedirect() {
  const { ready, roles } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (!ready) return;
    const home = homeFor(roles);
    // Luôn gọi để chỉ chuyển hướng ở lần tải đầu
    const firstLoadAtHome = consumeInitialLoadAt("/");
    if (home !== "/" && firstLoadAtHome) router.replace(home);
  }, [ready, roles, router]);

  return null;
}
