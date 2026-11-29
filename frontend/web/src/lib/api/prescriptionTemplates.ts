import { http, qs } from "./client";
import type {
  PrescriptionTemplate,
  PrescriptionTemplateRequest,
  PrescriptionTemplateSummary,
} from "@/types";

// Số thuốc tối đa trong một mẫu
export const TEMPLATE_MAX_ITEMS = 30;

// API đơn mẫu dùng chung
export const prescriptionTemplateApi = {
  // Lọc đơn mẫu theo tên
  list: (q?: string) =>
    http.get<PrescriptionTemplateSummary[]>(`/prescription-templates${qs({ q: q?.trim() })}`),
  get: (id: string) => http.get<PrescriptionTemplate>(`/prescription-templates/${id}`),
  create: (body: PrescriptionTemplateRequest) =>
    http.post<PrescriptionTemplate>("/prescription-templates", body),
  update: (id: string, body: PrescriptionTemplateRequest) =>
    http.put<PrescriptionTemplate>(`/prescription-templates/${id}`, body),
  // Xoá hẳn đơn mẫu
  remove: (id: string) => http.del<void>(`/prescription-templates/${id}`),
};
