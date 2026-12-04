import type {
  AdminDoctorDecisionResponse,
  AdminDoctorDetail,
  AdminDoctorPage,
  DoctorProfile,
  DoctorProfileUpdateRequest,
  DoctorSchedule,
  DoctorScheduleCreateRequest,
  DoctorScheduleDeleteResponse,
  PublicDoctor,
} from "../types/doctor";
import { apiClient } from "./apiClient";

export function getDoctor(doctorId: number): Promise<PublicDoctor> {
  return apiClient<PublicDoctor>(
    { url: `/api/v1/doctors/${doctorId}`, method: "GET" },
    false,
  );
}

export function getDoctorProfile(): Promise<DoctorProfile> {
  return apiClient<DoctorProfile>({
    url: "/api/v1/doctors/profile",
    method: "GET",
  });
}

export function updateDoctorProfile(
  request: DoctorProfileUpdateRequest,
): Promise<DoctorProfile> {
  return apiClient<DoctorProfile>({
    url: "/api/v1/doctors/profile",
    method: "PUT",
    data: request,
  });
}

export function getOwnDoctorSchedules(
  date?: string,
): Promise<DoctorSchedule[]> {
  return apiClient<DoctorSchedule[]>({
    url: "/api/v1/doctors/schedules",
    method: "GET",
    params: date ? { date } : undefined,
  });
}

export function createDoctorSchedules(
  request: DoctorScheduleCreateRequest,
): Promise<DoctorSchedule[]> {
  return apiClient<DoctorSchedule[]>({
    url: "/api/v1/doctors/schedules",
    method: "POST",
    data: request,
  });
}

// 예약 가능한 본인 진료 스케줄 삭제
export function deleteDoctorSchedule(
  scheduleId: number,
): Promise<DoctorScheduleDeleteResponse> {
  return apiClient<DoctorScheduleDeleteResponse>({
    url: `/api/v1/doctors/schedules/${scheduleId}`,
    method: "DELETE",
  });
}

export function getAdminDoctors(
  status: string | undefined,
  page: number,
): Promise<AdminDoctorPage> {
  return apiClient<AdminDoctorPage>({
    url: "/api/v1/admin/doctors",
    method: "GET",
    params: { status: status || undefined, page },
  });
}
export function getAdminDoctor(doctorId: number): Promise<AdminDoctorDetail> {
  return apiClient<AdminDoctorDetail>({
    url: `/api/v1/admin/doctors/${doctorId}`,
    method: "GET",
  });
}

// 관리자의 의사 정보 수정
export function updateAdminDoctor(
  doctorId: number,
  request: DoctorProfileUpdateRequest,
): Promise<AdminDoctorDetail> {
  return apiClient<AdminDoctorDetail>({
    url: `/api/v1/admin/doctors/${doctorId}`,
    method: "PUT",
    data: request,
  });
}

export function approveDoctor(
  doctorId: number,
): Promise<AdminDoctorDecisionResponse> {
  return apiClient<AdminDoctorDecisionResponse>({
    url: `/api/v1/admin/doctors/${doctorId}/approve`,
    method: "PATCH",
  });
}

export function rejectDoctor(
  doctorId: number,
): Promise<AdminDoctorDecisionResponse> {
  return apiClient<AdminDoctorDecisionResponse>({
    url: `/api/v1/admin/doctors/${doctorId}/reject`,
    method: "PATCH",
  });
}
