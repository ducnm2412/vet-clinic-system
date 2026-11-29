import type { ReactNode } from "react";
import { UserLayout } from "@/components/user/UserLayout";

// Khung chung có sidebar cho các trang /user
export default function Layout({ children }: { children: ReactNode }) {
  return <UserLayout>{children}</UserLayout>;
}
