import { redirect } from "next/navigation";

// Chuyển đường dẫn cũ sang trang Lịch khám
export default function Page() {
  redirect("/admin/appointments");
}
