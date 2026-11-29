"use client";

import type { ReactNode } from "react";
import { RouteGuard } from "@/lib/auth";

// Chỉ cho khách hàng vào, quyền thật do backend kiểm tra
export function CustomerOnly({ children }: { children: ReactNode }) {
  return <RouteGuard allow={["CUSTOMER"]}>{children}</RouteGuard>;
}
