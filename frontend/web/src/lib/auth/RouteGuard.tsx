"use client";

import { useEffect, type ReactNode } from "react";
import { usePathname, useRouter } from "next/navigation";
import { useAuth } from "./context";
import type { Role } from "@/types";

// Chặn route ở giao diện, quyền thật do backend kiểm tra
export function RouteGuard({ allow, children }: { allow: Role[]; children: ReactNode }) {
  const { ready, roles, email, signedOut } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  const allowed = roles.some((r) => allow.includes(r));

  useEffect(() => {
    if (!ready) return;
    if (!email) {
      // Tự đăng xuất thì không gắn next
      if (signedOut) return;
      router.replace(`/login?next=${encodeURIComponent(pathname)}`);
    } else if (!allowed) {
      router.replace("/unauthorized");
    }
  }, [ready, email, allowed, router, pathname, signedOut]);

  // Chưa sẵn sàng hoặc không có quyền thì không vẽ nội dung
  if (!ready || !email || !allowed) {
    return (
      <div className="flex min-h-64 items-center justify-center">
        <span
          aria-label="Đang kiểm tra quyền truy cập"
          role="status"
          className="size-5 animate-spin rounded-full border-2 border-moss border-t-transparent"
        />
      </div>
    );
  }

  return <>{children}</>;
}
