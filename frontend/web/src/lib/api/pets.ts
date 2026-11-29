import { http } from "./client";
import { devMock, mockPet, mockPetHistory, mockPets } from "./mock-account"; // MOCK-TẠM
import type { MedicalRecord, MedicalRecordRequest, Pet, PetRequest } from "@/types";

// API thú cưng ở pet-service

// Thú cưng của khách đang đăng nhập
export const myPetApi = {
  list: () => devMock(http.get<Pet[]>("/pets/me"), () => mockPets), // MOCK-TẠM
  get: (id: string) => devMock(http.get<Pet>(`/pets/me/${id}`), () => mockPet(id)), // MOCK-TẠM
  add: (body: PetRequest) => http.post<Pet>("/pets/me", body),
  update: (id: string, body: PetRequest) => http.put<Pet>(`/pets/me/${id}`, body),
  remove: (id: string) => http.del<void>(`/pets/me/${id}`),
  // Tải ảnh đại diện thú cưng
  uploadPhoto: (id: string, file: File) => {
    const form = new FormData();
    form.append("file", file);
    return http.postForm<Pet>(`/pets/me/${id}/photo`, form);
  },
  // Lịch sử khám của thú cưng
  history: (id: string) => devMock(http.get<MedicalRecord[]>(`/pets/me/${id}/medical-records`), () => mockPetHistory(id)), // MOCK-TẠM
};

// Tra cứu thú cưng cho nhân viên nội bộ
export const petLookupApi = {
  list: () => http.get<Pet[]>("/pets"),
  byId: (id: string) => http.get<Pet>(`/pets/${id}`),
  // Thú cưng của nhiều chủ trong một lượt gọi
  byOwners: (ownerUserIds: string[]) =>
    http.get<Pet[]>(`/pets/by-owners?ownerUserIds=${ownerUserIds.map(encodeURIComponent).join(",")}`),
  // Lịch sử khám của một thú cưng
  history: (petId: string) => http.get<MedicalRecord[]>(`/pets/${petId}/medical-records`),

  // Nhân viên tạo hồ sơ thú cưng hộ khách
  createFor: (ownerUserId: string, pet: PetRequest) =>
    http.post<Pet>("/pets", { ownerUserId, pet }),
};

// API bệnh án và đơn thuốc
export const medicalRecordApi = {
  // Tạo hoặc sửa bệnh án
  save: (appointmentId: string, body: MedicalRecordRequest) =>
    http.put<MedicalRecord>(`/medical-records/by-appointment/${appointmentId}`, body),

  byAppointment: (appointmentId: string) =>
    http.get<MedicalRecord>(`/medical-records/by-appointment/${appointmentId}`),

  // Đánh dấu khách đã nhận thuốc
  markReceived: (appointmentId: string) =>
    http.put<MedicalRecord>(`/medical-records/by-appointment/${appointmentId}/receive`),

  // Bệnh án đã thanh toán chờ giao thuốc
  pending: () => http.get<MedicalRecord[]>("/medical-records/pending"),

  // Bệnh án còn treo của bác sĩ đang đăng nhập
  mine: () => http.get<MedicalRecord[]>("/medical-records/mine/outstanding"),
};
