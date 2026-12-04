import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  approveDoctor,
  createDoctorSchedules,
  deleteDoctorSchedule,
  getAdminDoctor,
  getAdminDoctors,
  getDoctor,
  getDoctorProfile,
  getOwnDoctorSchedules,
  rejectDoctor,
  updateAdminDoctor,
  updateDoctorProfile,
} from "../../api/doctorApi";
import type { DoctorProfileUpdateRequest } from "../../types/doctor";

export const doctorKeys = {
  detail: (doctorId: number) => ["doctors", doctorId] as const,
  profile: ["doctor", "profile"] as const,
  schedules: (date?: string) => ["doctor", "schedules", date ?? "all"] as const,
  adminList: (status: string | undefined, page: number) =>
    ["admin", "doctors", "list", status ?? "all", page] as const,
  adminDetail: (doctorId: number) => ["admin", "doctors", doctorId] as const,
};

export function useDoctorQuery(doctorId: number) {
  return useQuery({
    queryKey: doctorKeys.detail(doctorId),
    queryFn: () => getDoctor(doctorId),
    enabled: Number.isInteger(doctorId) && doctorId > 0,
  });
}

export function useDoctorProfileQuery() {
  return useQuery({ queryKey: doctorKeys.profile, queryFn: getDoctorProfile });
}

export function useUpdateDoctorProfileMutation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: updateDoctorProfile,
    onSuccess: (profile) =>
      queryClient.setQueryData(doctorKeys.profile, profile),
  });
}

export function useOwnDoctorSchedulesQuery(date?: string) {
  return useQuery({
    queryKey: doctorKeys.schedules(date),
    queryFn: () => getOwnDoctorSchedules(date),
  });
}

export function useCreateDoctorSchedulesMutation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: createDoctorSchedules,
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: ["doctor", "schedules"] }),
  });
}

export function useDeleteDoctorScheduleMutation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: deleteDoctorSchedule,
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: ["doctor", "schedules"] }),
  });
}

export function useAdminDoctorsQuery(status: string | undefined, page: number) {
  return useQuery({
    queryKey: doctorKeys.adminList(status, page),
    queryFn: () => getAdminDoctors(status, page),
  });
}
export function useAdminDoctorQuery(doctorId: number) {
  return useQuery({
    queryKey: doctorKeys.adminDetail(doctorId),
    queryFn: () => getAdminDoctor(doctorId),
    enabled: Number.isInteger(doctorId) && doctorId > 0,
  });
}

// 관리자의 의사 정보 수정 후 상세는 응답으로 갱신하고 목록은 다시 조회
export function useAdminDoctorUpdateMutation(doctorId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: DoctorProfileUpdateRequest) =>
      updateAdminDoctor(doctorId, request),
    onSuccess: async (doctor) => {
      queryClient.setQueryData(doctorKeys.adminDetail(doctorId), doctor);
      await queryClient.invalidateQueries({
        queryKey: ["admin", "doctors", "list"],
      });
    },
  });
}

export function useDoctorDecisionMutation(doctorId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (decision: "approve" | "reject") =>
      decision === "approve" ? approveDoctor(doctorId) : rejectDoctor(doctorId),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: doctorKeys.adminDetail(doctorId),
        }),
        queryClient.invalidateQueries({
          queryKey: ["admin", "doctors", "list"],
        }),
      ]);
    },
  });
}
