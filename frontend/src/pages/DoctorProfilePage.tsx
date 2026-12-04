import { useEffect, useState, type FormEvent } from "react";
import { getApiErrorMessage } from "../api/apiError";
import { LoadingScreen } from "../components/LoadingScreen";
import { QueryError } from "../components/QueryError";
import {
  useDoctorProfileQuery,
  useUpdateDoctorProfileMutation,
} from "../features/doctors/doctorQueries";
import { useHospitalOptionsQuery } from "../features/hospitals/hospitalQueries";
import type { DoctorProfileUpdateRequest } from "../types/doctor";

const EMPTY_FORM: DoctorProfileUpdateRequest = {
  hospitalId: 0,
  name: "",
  licenseNumber: "",
  specialty: "",
};
const STATUS_LABEL = {
  PENDING: "승인 대기",
  ACTIVE: "승인 완료",
  REJECTED: "승인 거절",
} as const;
// 상태별 안내 문구
const STATUS_NOTICE = {
  PENDING: "관리자 승인 전까지 의사 정보를 수정할 수 있습니다.",
  ACTIVE:
    "승인된 의사 정보는 변경할 수 없습니다. 변경이 필요하면 관리자에게 문의해 주세요.",
  REJECTED:
    "의사 인증이 거절되었습니다. 정보를 수정해 저장하면 다시 승인을 요청합니다.",
} as const;

export function DoctorProfilePage() {
  const profileQuery = useDoctorProfileQuery();
  const hospitalsQuery = useHospitalOptionsQuery();
  const updateMutation = useUpdateDoctorProfileMutation();
  const [form, setForm] = useState(EMPTY_FORM);
  const hospitals =
    hospitalsQuery.data?.pages.flatMap((page) => page.content) ?? [];

  useEffect(() => {
    if (!profileQuery.data) return;
    const profile = profileQuery.data;
    setForm({
      hospitalId: profile.hospitalId,
      name: profile.doctorName,
      licenseNumber: profile.licenseNumber,
      specialty: profile.specialty ?? "",
    });
  }, [profileQuery.data]);

  if (profileQuery.isPending) return <LoadingScreen />;
  if (profileQuery.isError)
    return (
      <QueryError
        error={profileQuery.error}
        onRetry={() => profileQuery.refetch()}
      />
    );

  const status = profileQuery.data.status;
  const editable = status !== "ACTIVE";   // 승인 완료 후에는 수정 불가

  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    updateMutation.mutate({
      ...form,
      name: form.name.trim(),
      licenseNumber: form.licenseNumber.trim(),
      specialty: form.specialty.trim(),
    });
  };

  return (
    <section className="mx-auto max-w-2xl rounded-xl border border-slate-200 bg-white p-8 shadow-sm">
      <div className="flex items-start justify-between gap-4">
        <h1 className="text-2xl font-bold">내 프로필</h1>
        <span className="rounded-full bg-slate-100 px-3 py-1 text-sm font-semibold">
          {STATUS_LABEL[status]}
        </span>
      </div>
      <p
        className={`mt-6 rounded-md p-3 text-sm ${
          status === "REJECTED"
            ? "bg-red-50 text-red-700"
            : "bg-slate-50 text-slate-600"
        }`}
      >
        {STATUS_NOTICE[status]}
      </p>
      <form className="mt-6" onSubmit={submit}>
        <fieldset disabled={!editable} className="space-y-5">
        <label className="block text-sm font-medium text-slate-700">
          이름
          <input
            required
            value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
            className="mt-2 w-full rounded-md border border-slate-300 px-3 py-2.5"
          />
        </label>
        <label className="block text-sm font-medium text-slate-700">
          소속 병원
          <select
            required
            value={form.hospitalId || ""}
            onChange={(e) =>
              setForm({ ...form, hospitalId: Number(e.target.value) })
            }
            className="mt-2 w-full rounded-md border border-slate-300 px-3 py-2.5"
          >
            <option value="">병원 선택</option>
            {profileQuery.data &&
              !hospitals.some(
                (hospital) => hospital.id === profileQuery.data.hospitalId,
              ) && (
                <option value={profileQuery.data.hospitalId}>
                  {profileQuery.data.hospitalName}
                </option>
              )}
            {hospitals.map((hospital) => (
              <option key={hospital.id} value={hospital.id}>
                {hospital.name} · {hospital.region}
              </option>
            ))}
          </select>
          {hospitalsQuery.hasNextPage && (
            <button
              type="button"
              onClick={() => hospitalsQuery.fetchNextPage()}
              disabled={hospitalsQuery.isFetchingNextPage}
              className="mt-2 text-xs font-semibold text-blue-600 disabled:opacity-60"
            >
              {hospitalsQuery.isFetchingNextPage
                ? "병원 목록을 불러오는 중..."
                : "병원 더 보기"}
            </button>
          )}
        </label>
        {hospitalsQuery.isError && (
          <p className="text-sm text-red-700">
            병원 목록을 불러오지 못했습니다.
          </p>
        )}
        <label className="block text-sm font-medium text-slate-700">
          면허번호
          <input
            required
            value={form.licenseNumber}
            onChange={(e) =>
              setForm({ ...form, licenseNumber: e.target.value })
            }
            className="mt-2 w-full rounded-md border border-slate-300 px-3 py-2.5"
          />
        </label>
        <label className="block text-sm font-medium text-slate-700">
          진료과
          <input
            required
            maxLength={100}
            value={form.specialty}
            onChange={(e) => setForm({ ...form, specialty: e.target.value })}
            className="mt-2 w-full rounded-md border border-slate-300 px-3 py-2.5"
          />
        </label>
        </fieldset>
        {updateMutation.isError && (
          <p
            role="alert"
            className="mt-5 rounded-md bg-red-50 p-3 text-sm text-red-700"
          >
            {getApiErrorMessage(updateMutation.error)}
          </p>
        )}
        {updateMutation.isSuccess && (
          <p
            role="status"
            className="mt-5 rounded-md bg-green-50 p-3 text-sm text-green-700"
          >
            저장되었습니다. 관리자 승인을 기다려 주세요.
          </p>
        )}
        {editable && (
          <button
            disabled={updateMutation.isPending || hospitalsQuery.isPending}
            className="mt-5 w-full rounded-md bg-blue-600 px-4 py-2.5 font-semibold text-white disabled:opacity-60"
          >
            {updateMutation.isPending
              ? "저장 중..."
              : status === "REJECTED"
                ? "수정 후 재신청"
                : "프로필 저장"}
          </button>
        )}
      </form>
    </section>
  );
}
