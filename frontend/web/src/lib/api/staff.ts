import { http, qs } from "./client";
import type {
  AttendanceAbsence,
  AttendanceRecord,
  Leave,
  LeaveCreateRequest,
  LeaveCreateResult,
  Shift,
  ShiftCreateRequest,
  ShiftCreateResult,
  Timesheet,
} from "@/types";

export interface DateRange {
  from: string;
  to: string;
}

// API chấm công của chính mình
export const attendanceApi = {
  checkIn: (note?: string) => http.post<AttendanceRecord>("/staff/attendance/check-in", { note }),
  checkOut: (note?: string) => http.post<AttendanceRecord>("/staff/attendance/check-out", { note }),

  // Bản ghi chấm công hôm nay
  today: () => http.get<AttendanceRecord | null>("/staff/attendance/me/today"),

  mine: (range: DateRange) => http.get<AttendanceRecord[]>(`/staff/attendance/me${qs({ ...range })}`),

  // Chấm công của cả phòng khám
  all: (range: DateRange, userId?: string) =>
    http.get<AttendanceRecord[]>(`/staff/attendance${qs({ ...range, userId })}`),

  // Các ngày có ca mà không chấm công
  absences: (range: DateRange, userId?: string) =>
    http.get<AttendanceAbsence[]>(`/staff/attendance/absences${qs({ ...range, userId })}`),

  // Bảng công theo kỳ
  timesheet: (range: DateRange, userId?: string) =>
    http.get<Timesheet>(`/staff/attendance/timesheet${qs({ ...range, userId })}`),
};

// API ngày nghỉ do admin ghi
export const leaveApi = {
  search: (range: DateRange, userId?: string) =>
    http.get<Leave[]>(`/staff/leaves${qs({ ...range, userId })}`),

  create: (body: LeaveCreateRequest) => http.post<LeaveCreateResult>("/staff/leaves", body),

  remove: (id: string) => http.del<void>(`/staff/leaves/${id}`),
};

// API xếp ca trực
export const shiftApi = {
  search: (range: DateRange, userId?: string) =>
    http.get<Shift[]>(`/staff/shifts${qs({ ...range, userId })}`),

  create: (body: ShiftCreateRequest) => http.post<ShiftCreateResult>("/staff/shifts", body),

  remove: (id: string) => http.del<void>(`/staff/shifts/${id}`),
};
