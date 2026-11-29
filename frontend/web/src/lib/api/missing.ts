// Các màn hình chưa có API backend

export interface MissingEndpoint {
  // Nhãn hiển thị
  label: string;
  // Endpoint đề xuất
  suggested: string;
  // Lý do chưa có
  reason: string;
}

export const MISSING: Record<string, MissingEndpoint> = {
  petMedicalHistory: {
    label: "Lịch sử khám của thú cưng",
    suggested: "GET /booking/pets/{petId}/medical-records",
    reason: "Bệnh án hiện chỉ tra được theo từng lịch hẹn (VD-17).",
  },
  notifications: {
    label: "Thông báo trong ứng dụng",
    suggested: "GET /notifications?unreadOnly=&page=&size=",
    reason: "notification-service thuần tiêu thụ sự kiện, không có REST endpoint.",
  },
};

export type MissingKey = keyof typeof MISSING;
