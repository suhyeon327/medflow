export type DoctorStatus = "PENDING" | "ACTIVE" | "REJECTED";

export interface PublicDoctor {
  doctorId: number;
  doctorName: string;
  hospitalId: number;
  hospitalName: string;
  specialty: string | null;
  contact: string;   // 병원 대표번호
}

export interface DoctorProfile extends Omit<PublicDoctor, "contact"> {
  licenseNumber: string;
  status: DoctorStatus;
}

export interface DoctorProfileUpdateRequest {
  hospitalId: number;
  name: string;
  licenseNumber: string;
  specialty: string;
}

export interface DoctorScheduleDeleteResponse {
  scheduleId: number;
  message: string;
}

export interface DoctorSchedule {
  scheduleId: number;
  date: string;
  startTime: string;
  endTime: string;
}

export interface DoctorScheduleCreateRequest {
  date: string;
  startTime: string;
  endTime: string;
}

export interface AdminDoctorDetail extends DoctorProfile {
  email: string;
}

export interface AdminDoctorDecisionResponse {
  doctorId: number;
  message: string;
}
export interface AdminDoctorListItem {
  doctorId: number;
  doctorName: string;
  hospitalName: string;
  licenseNumber: string;
  status: DoctorStatus;
}

export interface AdminDoctorPage {
  content: AdminDoctorListItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
