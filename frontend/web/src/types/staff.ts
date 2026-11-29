// Một ca trực của nhân viên hoặc bác sĩ
export interface Shift {
  id: string;
  userId: string;
  // Ngày dạng yyyy-MM-dd
  date: string;
  // Giờ dạng HH:mm:ss
  startTime: string;
  endTime: string;
  note: string | null;
}

export interface ShiftCreateRequest {
  userId: string;
  // Các ngày cần xếp ca
  dates: string[];
  // Giờ bắt đầu, bỏ trống thì dùng giờ làm việc mặc định
  startTime?: string;
  endTime?: string;
  note?: string;
}

export interface ShiftCreateResult {
  created: Shift[];
  // Các ngày đã có ca từ trước
  skipped: string[];
}

// Một ngày nghỉ do admin ghi
export interface Leave {
  id: string;
  userId: string;
  // Ngày dạng yyyy-MM-dd
  date: string;
  reason: string | null;
}

export interface LeaveCreateRequest {
  userId: string;
  dates: string[];
  reason?: string;
}

export interface LeaveCreateResult {
  created: Leave[];
  // Các ngày đã ghi nghỉ từ trước
  skipped: string[];
  // Số ca bị gỡ do nghỉ
  removedShifts: number;
}

export interface AttendanceRecord {
  id: string;
  userId: string;
  date: string;
  checkInAt: string;
  checkOutAt: string | null;
  // Số phút làm việc
  workedMinutes: number;
  // Giờ bắt đầu ca được xếp, null khi ngoài ca
  shiftStart: string | null;
  shiftEnd: string | null;
  // Số phút vào muộn
  lateMinutes: number;
  // Số phút ra sớm
  earlyLeaveMinutes: number;
  note: string | null;
  // Giờ ra do hệ thống tự điền
  autoClosed: boolean;
}

export interface TimesheetRow {
  userId: string;
  daysWorked: number;
  totalMinutes: number;
  daysMissingCheckOut: number;
  shiftsAssigned: number;
  daysLate: number;
  daysEarlyLeave: number;
  // Số ngày vắng mặt
  daysAbsent: number;
}

// Một ngày có ca nhưng không chấm công
export interface AttendanceAbsence {
  userId: string;
  date: string;
  shiftStart: string;
  shiftEnd: string;
}

export interface Timesheet {
  from: string;
  to: string;
  rows: TimesheetRow[];
}
