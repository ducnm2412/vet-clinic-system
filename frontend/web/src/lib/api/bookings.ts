import { ApiError, http, qs } from "./client";
import { mockServices, withMock } from "./mock-data"; // MOCK-TẠM
import { devMock, mockAppointments } from "./mock-account"; // MOCK-TẠM
import type {
  Appointment,
  AppointmentDetail,
  AppointmentFilter,
  AppointmentRequest,
  AppointmentSlot,
  AppointmentStatus,
  AvailableTime,
  ClinicHour,
  ClinicService,
  ClinicServiceRequest,
  DoctorAvailability,
  ProposeTimeRequest,
  SuggestedSlot,
} from "@/types";

export const bookingApi = {
  // Đặt lịch, backend tự gán bác sĩ
  create: (body: AppointmentRequest) =>
    http.post<Appointment>("/booking/appointments", body),

  // Gửi yêu cầu đặt lịch theo giờ mong muốn
  request: (body: AppointmentRequest) =>
    http.post<Appointment>("/booking/appointments/requests", body),

  // Các mốc giờ còn chỗ trong ngày
  clinicHours: (date: string) =>
    http.get<ClinicHour[]>(`/booking/clinic-hours${qs({ date })}`),

  // Lịch đang chờ xếp hoặc chờ khách đồng ý
  awaiting: () => http.get<Appointment[]>("/booking/appointments/awaiting"),

  // Bác sĩ có thể xếp vào lịch này
  availableDoctors: (id: string, when?: { date: string; time: string }) =>
    http.get<DoctorAvailability[]>(
      `/booking/appointments/${id}/available-doctors${qs({ date: when?.date, time: when?.time })}`,
    ),

  // Xếp bác sĩ đúng giờ khách chọn
  assign: (id: string, doctorUserId: string) =>
    http.put<Appointment>(`/booking/appointments/${id}/assign`, {
      doctorUserId,
    }),

  // Đề xuất giờ khác cho khách
  propose: (id: string, body: ProposeTimeRequest) =>
    http.put<Appointment>(`/booking/appointments/${id}/propose`, body),

  // Khách đồng ý giờ đề xuất
  acceptProposal: (id: string) =>
    http.put<Appointment>(`/booking/appointments/${id}/accept-proposal`),

  mine: () => devMock(http.get<Appointment[]>("/booking/appointments/me"), () => mockAppointments), // MOCK-TẠM

  // Lễ tân đặt lịch hộ khách tại quầy
  createWalkIn: (customerUserId: string, customerEmail: string | undefined, appointment: AppointmentRequest) =>
    http.post<Appointment>("/booking/appointments/walk-in", {
      customerUserId,
      customerEmail,
      appointment,
    }),

  // Lịch của bác sĩ đang đăng nhập
  forMeAsDoctor: (date?: string) =>
    http.get<Appointment[]>(`/booking/appointments/doctor/me${qs({ date })}`),

  // Tra cứu lịch cho nhân viên và quản trị
  search: (filter: AppointmentFilter = {}) =>
    http.get<Appointment[]>(
      `/booking/appointments${qs({
        date: filter.date,
        status: filter.status,
        doctorUserId: filter.doctorUserId,
      })}`,
    ),

  byId: (id: string) =>
    http.get<AppointmentDetail>(`/booking/appointments/${id}`),

  cancel: (id: string) =>
    http.put<Appointment>(`/booking/appointments/${id}/cancel`),

  updateStatus: (id: string, status: AppointmentStatus) =>
    http.put<Appointment>(`/booking/appointments/${id}/status`, { status }),

  availableTimes: (date: string) =>
    http.get<AvailableTime[]>(`/booking/available-times${qs({ date })}`),

  // Sinh khung giờ cho bác sĩ trong một ngày
  generateSlots: (doctorUserId: string, date: string) =>
    http.post<AppointmentSlot[]>("/booking/slots/generate", {
      doctorUserId,
      date,
    }),
};

// API danh mục dịch vụ khám
export const clinicServiceApi = {
  // Gửi kèm token nếu có để thấy cả dịch vụ đã ngừng
  list: () =>
    withMock(
      http.get<ClinicService[]>("/booking/services"),
      () => mockServices,
    ), // MOCK-TẠM
  create: (body: ClinicServiceRequest) =>
    http.post<ClinicService>("/booking/services", body),
  update: (id: string, body: ClinicServiceRequest) =>
    http.put<ClinicService>(`/booking/services/${id}`, body),
  // Ngừng cung cấp dịch vụ thay vì xoá
  hide: (id: string) => http.put<ClinicService>(`/booking/services/${id}/hide`),
  unhide: (id: string) =>
    http.put<ClinicService>(`/booking/services/${id}/unhide`),
};

// Lấy các khung giờ gợi ý từ lỗi 409
export function suggestionsFrom(error: unknown): SuggestedSlot[] {
  if (!(error instanceof ApiError) || error.status !== 409) return [];
  const body = error.body as { suggestions?: SuggestedSlot[] } | null;
  return body?.suggestions ?? [];
}
