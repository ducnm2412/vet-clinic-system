"use client";

import { useQuery } from "@tanstack/react-query";
import { ApiError, authApi, staffApi } from "@/lib/api";
import { formatDate } from "@/lib/utils/format";
import { USER_STATUS } from "@/lib/utils/status";
import type { CurrentUser, StaffProfile } from "@/types";
import { PageHeader } from "@/components/layout/DashboardShell";
import {
  DataTable,
  EmptyState,
  ErrorState,
  StatusTag,
  TableFrame,
  TableSkeleton,
  type Column,
} from "@/components/ui";

type StaffRow = { user: CurrentUser; profile: StaffProfile | undefined };

// Trang danh sách nhân viên, ghép tài khoản với hồ sơ nhân sự
export default function AdminStaffPage() {
  // Lấy tối đa 100 tài khoản nhân viên
  const users = useQuery({
    queryKey: ["admin-users", { role: "STAFF", size: 100 }],
    queryFn: () => authApi.listUsers({ role: "STAFF", size: 100 }),
  });
  const profiles = useQuery({ queryKey: ["staff"], queryFn: staffApi.list });

  const byUserId = new Map((profiles.data ?? []).map((p) => [p.userId, p]));
  const rows: StaffRow[] = (users.data?.content ?? []).map((user) => ({ user, profile: byUserId.get(user.id) }));

  const columns: Column<StaffRow>[] = [
    {
      key: "name",
      header: "Họ tên",
      cell: ({ user }) => (
        <span>
          <span className="block font-medium text-ink">{`${user.firstName} ${user.lastName}`.trim()}</span>
          <span className="block break-all text-sm text-bark">{user.email}</span>
        </span>
      ),
    },
    {
      key: "position",
      header: "Vị trí",
      cell: ({ profile }) =>
        profile?.position ? profile.position : <span className="text-bark">{profile ? "Chưa ghi" : "Chưa điền hồ sơ"}</span>,
    },
    { key: "phone", header: "Điện thoại", hideBelow: "md", cell: ({ profile }) => profile?.phone || "—" },
    {
      key: "hire",
      header: "Ngày vào làm",
      hideBelow: "lg",
      cell: ({ profile }) => <span className="text-bark tnum">{formatDate(profile?.hireDate)}</span>,
    },
    { key: "status", header: "Trạng thái", cell: ({ user }) => <StatusTag status={USER_STATUS[user.status]} /> },
  ];

  const loading = users.isLoading || profiles.isLoading;
  // Chỉ báo lỗi khi không tải được danh sách tài khoản
  const failed = users.isError ? users : null;

  return (
    <>
      <PageHeader title="Nhân viên" description="Nhân viên quầy của phòng khám và hồ sơ nhân sự của họ." />

      {profiles.isError && !users.isError && (
        <ErrorState
          className="mb-4"
          message="Không tải được hồ sơ nhân sự — đang hiện tên và email, thiếu vị trí và điện thoại."
          onRetry={() => profiles.refetch()}
        />
      )}

      <TableFrame title="Danh sách nhân viên" count={users.data?.totalElements}>
        {loading ? (
          <TableSkeleton rows={4} cols={4} />
        ) : failed ? (
          <div className="p-4">
            <ErrorState
              message={failed.error instanceof ApiError ? failed.error.message : "Không tải được danh sách."}
              onRetry={() => failed.refetch()}
            />
          </div>
        ) : (
          <DataTable
            caption="Nhân viên phòng khám"
            rows={rows}
            keyOf={(r) => r.user.id}
            columns={columns}
            empty={
              <EmptyState
                title="Chưa có nhân viên nào"
                description="Tạo tài khoản vai trò Nhân viên để họ đăng nhập và tự điền hồ sơ."
              />
            }
          />
        )}
      </TableFrame>
    </>
  );
}
