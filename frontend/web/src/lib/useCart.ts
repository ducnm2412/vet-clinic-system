"use client";

import { useQuery } from "@tanstack/react-query";
import { cartApi } from "@/lib/api";
import { useAuth } from "@/lib/auth";

// Giỏ hàng dùng chung, chỉ gọi khi là khách hàng
export function useCart() {
  const { email, hasRole } = useAuth();
  const enabled = Boolean(email) && hasRole("CUSTOMER");

  const query = useQuery({
    queryKey: ["cart"],
    queryFn: cartApi.get,
    enabled,
  });

  return {
    ...query,
    // Chỉ tải giỏ khi được phép
    enabled,
    itemCount: query.data?.totalItems ?? 0,
  };
}
