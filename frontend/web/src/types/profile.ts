export type PetGender = "MALE" | "FEMALE" | "UNKNOWN";

// Thông tin thú cưng
export interface Pet {
  id: string;
  // Mã người dùng của chủ nuôi
  ownerUserId: string;
  name: string;
  species: string;
  breed: string | null;
  gender: PetGender;
  dateOfBirth: string | null;
  weightKg: number | null;
  // Dị ứng thuốc hoặc thức ăn
  allergies: string | null;
  notes: string | null;
  // Đường dẫn ảnh thú cưng
  photoUrl: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PetRequest {
  name: string;
  species: string;
  breed?: string;
  gender: PetGender;
  dateOfBirth?: string;
  weightKg?: number;
  allergies?: string;
  notes?: string;
}

// Giới tính của khách hàng
export type CustomerGender = "MALE" | "FEMALE" | "OTHER";

export interface CustomerProfile {
  id: string;
  userId: string;
  phone: string | null;
  dateOfBirth: string | null;
  gender: CustomerGender | null;
  photoUrl: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CustomerProfileRequest {
  phone?: string;
  dateOfBirth?: string;
  gender?: CustomerGender;
}

// Một địa chỉ trong sổ địa chỉ
export interface Address {
  id: string;
  line1: string;
  line2: string | null;
  ward: string | null;
  city: string | null;
  isDefault: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface AddressRequest {
  line1: string;
  line2?: string;
  ward?: string;
  city?: string;
  isDefault?: boolean;
}

export interface DoctorProfile {
  id: string;
  userId: string;
  specialty: string | null;
  phone: string | null;
  bio: string | null;
  yearsOfExperience: number | null;
  // Đường dẫn ảnh bác sĩ
  photoUrl: string | null;
  createdAt: string;
  updatedAt: string;
}

// Thông tin công khai của bác sĩ
export interface DoctorPublic {
  id: string;
  userId: string;
  // Họ tên bác sĩ, có thể null
  fullName: string | null;
  specialty: string | null;
  bio: string | null;
  yearsOfExperience: number | null;
  photoUrl: string | null;
}

export interface DoctorLicense {
  id: string;
  licenseNumber: string;
  issuedBy: string | null;
  issuedDate: string | null;
  expiryDate: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface DoctorLicenseRequest {
  licenseNumber: string;
  issuedBy?: string;
  issuedDate?: string;
  expiryDate?: string;
}

// Thông tin tóm tắt của khách hàng
export interface CustomerSummary {
  userId: string;
  phone: string | null;
  // Địa chỉ mặc định của khách
  address: string | null;
}

export interface StaffProfile {
  id: string;
  userId: string;
  position: string | null;
  phone: string | null;
  hireDate: string | null;
  // Đường dẫn ảnh nhân viên
  photoUrl: string | null;
  createdAt: string;
  updatedAt: string;
}
