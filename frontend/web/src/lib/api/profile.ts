import { http } from "./client";
import { devMock, mockAddresses, mockProfile } from "./mock-account"; // MOCK-TẠM
import type {
  Address,
  AddressRequest,
  CustomerProfile,
  CustomerProfileRequest,
  CustomerSummary,
  DoctorLicense,
  DoctorLicenseRequest,
  DoctorProfile,
  DoctorPublic,
  StaffProfile,
} from "@/types";

function formOf(file: File): FormData {
  const form = new FormData();
  form.append("file", file);
  return form;
}

// Hồ sơ của khách hàng đang đăng nhập
export const customerApi = {
  me: () => devMock(http.get<CustomerProfile>("/profile/customer/me"), () => mockProfile), // MOCK-TẠM
  updateMe: (body: CustomerProfileRequest) =>
    http.put<CustomerProfile>("/profile/customer/me", body),
  uploadMyPhoto: (file: File) =>
    http.postForm<CustomerProfile>("/profile/customer/me/photo", formOf(file)),

  addresses: () => devMock(http.get<Address[]>("/profile/customer/me/addresses"), () => mockAddresses), // MOCK-TẠM
  addAddress: (body: AddressRequest) =>
    http.post<Address>("/profile/customer/me/addresses", body),
  updateAddress: (id: string, body: AddressRequest) =>
    http.put<Address>(`/profile/customer/me/addresses/${id}`, body),
  deleteAddress: (id: string) =>
    http.del<void>(`/profile/customer/me/addresses/${id}`),
};

// Hồ sơ của bác sĩ đang đăng nhập
export const doctorApi = {
  me: () => http.get<DoctorProfile>("/profile/doctor/me"),
  updateMe: (body: Partial<DoctorProfile>) =>
    http.put<DoctorProfile>("/profile/doctor/me", body),

  licenses: () => http.get<DoctorLicense[]>("/profile/doctor/me/licenses"),
  addLicense: (body: DoctorLicenseRequest) =>
    http.post<DoctorLicense>("/profile/doctor/me/licenses", body),
  updateLicense: (id: string, body: DoctorLicenseRequest) =>
    http.put<DoctorLicense>(`/profile/doctor/me/licenses/${id}`, body),
  deleteLicense: (id: string) =>
    http.del<void>(`/profile/doctor/me/licenses/${id}`),
  uploadMyPhoto: (file: File) =>
    http.postForm<DoctorProfile>("/profile/doctor/me/photo", formOf(file)),

  // Danh sách bác sĩ công khai
  listPublic: () => http.get<DoctorPublic[]>("/profile/doctors", true),
};

// API hồ sơ nhân viên
export const staffApi = {
  me: () => http.get<StaffProfile>("/profile/staff/me"),
  updateMe: (body: Partial<StaffProfile>) =>
    http.put<StaffProfile>("/profile/staff/me", body),
  uploadMyPhoto: (file: File) =>
    http.postForm<StaffProfile>("/profile/staff/me/photo", formOf(file)),
  // Danh sách nhân sự, chỉ admin
  list: () => http.get<StaffProfile[]>("/profile/staff"),
};

export const customerLookupApi = {
  // Điện thoại và địa chỉ của nhiều khách trong một lượt
  summary: (userIds: string[]) =>
    http.get<CustomerSummary[]>(
      `/profile/customers/summary?userIds=${userIds.map(encodeURIComponent).join(",")}`,
    ),

  // Xem hồ sơ một khách
  byId: (customerProfileId: string) =>
    http.get<CustomerProfile>(`/profile/customer/by-id/${customerProfileId}`),
};
