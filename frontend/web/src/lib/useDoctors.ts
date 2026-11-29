"use client";

import { useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { doctorApi } from "@/lib/api";
import type { DoctorPublic } from "@/types";

// Tra bác sĩ theo userId để hiện tên
export function useDoctorDirectory() {
  const doctors = useQuery({
    queryKey: ["doctors", "public"],
    queryFn: doctorApi.listPublic,
    // Danh sách bác sĩ ít đổi
    staleTime: 5 * 60_000,
  });

  const byUserId = useMemo(
    () => new Map((doctors.data ?? []).map((d) => [d.userId, d])),
    [doctors.data],
  );

  return {
    ...doctors,
    byUserId,
    // Nhãn ngắn cho một bác sĩ
    label: (userId: string | null | undefined) =>
      // Lịch chưa xếp thì chưa có bác sĩ
      userId ? doctorLabel(byUserId.get(userId), doctors.isLoading) : "Chưa xếp bác sĩ",
  };
}

export function doctorLabel(doctor: DoctorPublic | undefined, loading = false): string {
  if (loading) return "Đang tải…";
  // Không tìm thấy hồ sơ bác sĩ
  if (!doctor) return "Bác sĩ phòng khám";
  const name = doctor.fullName?.trim();
  if (name) return `BS. ${name}`;
  const specialty = doctor.specialty?.trim();
  return specialty ? `Bác sĩ ${specialty.charAt(0).toLowerCase()}${specialty.slice(1)}` : "Bác sĩ thú y";
}
