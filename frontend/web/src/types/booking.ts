import type { Pet } from "./profile";

export type AppointmentStatus =
  | "PENDING"
  // Chờ phòng khám xếp bác sĩ
  | "AWAITING_ASSIGNMENT"
  // Chờ khách đồng ý giờ đề xuất
  | "AWAITING_CUSTOMER"
  | "CONFIRMED"
  | "CANCELLED"
  | "COMPLETED"
  | "NO_SHOW";

// Trạng thái đơn thuốc
export type PrescriptionStatus = "PENDING" | "PAID" | "RECEIVED";

// Dữ liệu khách gửi khi đặt lịch
export interface AppointmentRequest {
  petId: string;
  date: string;
  startTime: string;
  // Dịch vụ khách chọn, không bắt buộc
  serviceId?: string;
  reason?: string;
}

// Một dịch vụ trong danh mục của phòng khám
export interface ClinicService {
  id: string;
  // Mã định danh dùng để chọn biểu tượng
  slug: string;
  name: string;
  description: string | null;
  durationMinutes: number;
  referencePrice: number | null;
  active: boolean;
  displayOrder: number;
}

export interface ClinicServiceRequest {
  slug: string;
  name: string;
  description?: string;
  durationMinutes?: number;
  referencePrice?: number;
  displayOrder?: number;
}

export interface Appointment {
  id: string;
  // Khung giờ đã xếp, null khi chưa xếp bác sĩ
  slotId: string | null;
  // Bác sĩ phụ trách, null khi chưa xếp
  doctorUserId: string | null;
  date: string;
  startTime: string;
  endTime: string;
  customerUserId: string;
  petId: string;
  // Dịch vụ khách chọn, có thể null
  serviceId: string | null;
  serviceName: string | null;
  reason: string | null;
  status: AppointmentStatus;
  createdAt: string;
  updatedAt: string;
  // Giờ phòng khám đề xuất
  proposedDate: string | null;
  proposedStartTime: string | null;
  // Giờ khách chọn ban đầu
  preferredDate: string | null;
  preferredStartTime: string | null;
}

// Một bác sĩ trong danh sách xếp lịch
export interface DoctorAvailability {
  doctorUserId: string;
  fullName: string | null;
  specialty: string | null;
  // Bác sĩ còn trống giờ đó
  free: boolean;
  // Giờ đó nằm trong ca trực
  onShift: boolean;
  // Số lịch trong ngày của bác sĩ
  dayLoad: number;
}

export interface ProposeTimeRequest {
  doctorUserId: string;
  date: string;
  startTime: string;
}

// Chi tiết lịch hẹn kèm hồ sơ thú cưng
export interface AppointmentDetail extends Appointment {
  // Dịch vụ và giá dùng để tính tiền khám
  billingServiceName?: string | null;
  billingServicePrice?: number | null;
  pet: Pet | null;
}

export interface AvailableTime {
  startTime: string;
  endTime: string;
  availableCount: number;
}

// Một mốc giờ đặt lịch và số chỗ còn lại
export interface ClinicHour {
  startTime: string;
  endTime: string;
  available: boolean;
  remaining: number;
}

export type SlotStatus = "AVAILABLE" | "BOOKED" | "CANCELLED";

// Khung giờ khám của bác sĩ trong một ngày
export interface AppointmentSlot {
  id: string;
  doctorUserId: string;
  date: string;
  startTime: string;
  endTime: string;
  status: SlotStatus;
  createdAt: string;
  updatedAt: string;
}

// Khung giờ gợi ý khi giờ đã chọn bị kín
export interface SuggestedSlot {
  date: string;
  startTime: string;
  endTime: string;
}

export interface PrescriptionItem {
  id: string;
  medicationName: string;
  dosage: string;
  frequency: string;
  durationDays: number | null;
  notes: string | null;
}

export interface PrescriptionItemRequest {
  medicationName: string;
  dosage: string;
  frequency: string;
  durationDays?: number;
  notes?: string;
}

export interface MedicalRecord {
  id: string;
  appointmentId: string;
  // Thông tin thú cưng chép vào bệnh án
  petId: string;
  customerUserId: string;
  doctorUserId: string;
  diagnosis: string;
  treatment: string | null;
  notes: string | null;
  status: PrescriptionStatus;
  prescriptionItems: PrescriptionItem[];
  createdAt: string;
  updatedAt: string;
}

export interface MedicalRecordRequest {
  diagnosis: string;
  treatment?: string;
  notes?: string;
  prescriptionItems?: PrescriptionItemRequest[];
}

export interface AppointmentFilter {
  date?: string;
  status?: AppointmentStatus;
  doctorUserId?: string;
}
