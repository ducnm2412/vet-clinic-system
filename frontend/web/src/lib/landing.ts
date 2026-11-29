import { attendanceApi } from "@/lib/api";
import { homeFor, isNextAllowedForRoles } from "@/config/nav";
import type { Role } from "@/types";

// Chọn trang đến sau khi đăng nhập
export async function landingFor(roles: Role[], next: string | null): Promise<string> {
  if (next && isNextAllowedForRoles(next, roles)) return next;

  const home = homeFor(roles);
  if (home !== "/doctor" && home !== "/staff") return home;

  try {
    const today = await attendanceApi.today();
    return today ? home : `${home}/attendance`;
  } catch {
    return home;
  }
}
