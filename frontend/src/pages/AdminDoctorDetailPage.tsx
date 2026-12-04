import { useState, type FormEvent } from "react";
import { useParams } from "react-router";
import { getApiErrorMessage } from "../api/apiError";
import { QueryError } from "../components/QueryError";
import {
  useAdminDoctorQuery,
  useAdminDoctorUpdateMutation,
  useDoctorDecisionMutation,
} from "../features/doctors/doctorQueries";
import { useHospitalOptionsQuery } from "../features/hospitals/hospitalQueries";
import type {
  AdminDoctorDetail,
  DoctorProfileUpdateRequest,
} from "../types/doctor";

const STATUS_LABEL = {
  PENDING: "승인 대기",
  ACTIVE: "승인 완료",
  REJECTED: "승인 거절",
} as const;

export function AdminDoctorDetailPage() {
  const doctorId = Number(useParams().doctorId);
  const doctorQuery = useAdminDoctorQuery(doctorId);
  const decisionMutation = useDoctorDecisionMutation(doctorId);
  const [editing, setEditing] = useState(false);

  if (!Number.isInteger(doctorId) || doctorId <= 0)
    return <QueryError error={new Error("올바르지 않은 의사 번호입니다.")} />;
  if (doctorQuery.isPending)
    return (
      <p role="status" className="text-sm text-slate-600">
        의사 정보를 불러오고 있습니다.
      </p>
    );
  if (doctorQuery.isError)
    return (
      <QueryError
        error={doctorQuery.error}
        onRetry={() => doctorQuery.refetch()}
      />
    );

  const doctor = doctorQuery.data;
  return (
    <section className="mx-auto max-w-2xl rounded-xl border border-slate-200 bg-white p-8 shadow-sm">
      <div className="flex items-start justify-between gap-4">
        <div>
          <p className="text-sm font-semibold text-blue-700">의사 인증 관리</p>
          <h1 className="mt-2 text-2xl font-bold">{doctor.doctorName} 의사</h1>
        </div>
        <span className="rounded-full bg-slate-100 px-3 py-1 text-sm font-semibold">
          {STATUS_LABEL[doctor.status]}
        </span>
      </div>
      {editing ? (
        <AdminDoctorEditForm doctor={doctor} onDone={() => setEditing(false)} />
      ) : (
        <>
          <dl className="mt-8 grid gap-5 sm:grid-cols-2">
            <div>
              <dt className="text-sm text-slate-500">이메일</dt>
              <dd className="mt-1 font-semibold">{doctor.email}</dd>
            </div>
            <div>
              <dt className="text-sm text-slate-500">면허번호</dt>
              <dd className="mt-1 font-semibold">{doctor.licenseNumber}</dd>
            </div>
            <div>
              <dt className="text-sm text-slate-500">소속 병원</dt>
              <dd className="mt-1 font-semibold">{doctor.hospitalName}</dd>
            </div>
            <div>
              <dt className="text-sm text-slate-500">진료과</dt>
              <dd className="mt-1 font-semibold">{doctor.specialty || "-"}</dd>
            </div>
          </dl>
          <button
            type="button"
            onClick={() => setEditing(true)}
            className="mt-6 text-sm font-semibold text-blue-600"
          >
            정보 수정
          </button>
        </>
      )}
      {decisionMutation.isError && (
        <p
          role="alert"
          className="mt-5 rounded-md bg-red-50 p-3 text-sm text-red-700"
        >
          {getApiErrorMessage(decisionMutation.error)}
        </p>
      )}
      {decisionMutation.isSuccess && (
        <p
          role="status"
          className="mt-5 rounded-md bg-green-50 p-3 text-sm text-green-700"
        >
          {decisionMutation.data.message}
        </p>
      )}
      {!editing && doctor.status === "PENDING" && (
        <div className="mt-7 flex gap-3">
          <button
            type="button"
            disabled={decisionMutation.isPending}
            onClick={() => decisionMutation.mutate("reject")}
            className="flex-1 rounded-md border border-red-300 px-4 py-2.5 font-semibold text-red-700 disabled:opacity-60"
          >
            거절
          </button>
          <button
            type="button"
            disabled={decisionMutation.isPending}
            onClick={() => decisionMutation.mutate("approve")}
            className="flex-1 rounded-md bg-blue-600 px-4 py-2.5 font-semibold text-white disabled:opacity-60"
          >
            승인
          </button>
        </div>
      )}
    </section>
  );
}

// 관리자가 의사 정보를 수정하는 폼: 상태는 바뀌지 않음
function AdminDoctorEditForm({
  doctor,
  onDone,
}: {
  doctor: AdminDoctorDetail;
  onDone: () => void;
}) {
  const updateMutation = useAdminDoctorUpdateMutation(doctor.doctorId);
  const hospitalsQuery = useHospitalOptionsQuery();
  const hospitals =
    hospitalsQuery.data?.pages.flatMap((page) => page.content) ?? [];
  const [form, setForm] = useState<DoctorProfileUpdateRequest>({
    hospitalId: doctor.hospitalId,
    name: doctor.doctorName,
    licenseNumber: doctor.licenseNumber,
    specialty: doctor.specialty ?? "",
  });

  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    updateMutation.mutate(
      {
        ...form,
        name: form.name.trim(),
        licenseNumber: form.licenseNumber.trim(),
        specialty: form.specialty.trim(),
      },
      { onSuccess: onDone },
    );
  };

  return (
    <form className="mt-8 space-y-5" onSubmit={submit}>
      <label className="block text-sm font-medium text-slate-700">
        이름
        <input
          required
          maxLength={50}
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
          {!hospitals.some((hospital) => hospital.id === doctor.hospitalId) && (
            <option value={doctor.hospitalId}>{doctor.hospitalName}</option>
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
        <p className="text-sm text-red-700">병원 목록을 불러오지 못했습니다.</p>
      )}
      <label className="block text-sm font-medium text-slate-700">
        면허번호
        <input
          required
          maxLength={30}
          value={form.licenseNumber}
          onChange={(e) => setForm({ ...form, licenseNumber: e.target.value })}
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
      {updateMutation.isError && (
        <p
          role="alert"
          className="rounded-md bg-red-50 p-3 text-sm text-red-700"
        >
          {getApiErrorMessage(updateMutation.error)}
        </p>
      )}
      <div className="flex gap-3">
        <button
          type="button"
          onClick={onDone}
          disabled={updateMutation.isPending}
          className="flex-1 rounded-md border border-slate-300 px-4 py-2.5 font-semibold text-slate-700 disabled:opacity-60"
        >
          취소
        </button>
        <button
          disabled={updateMutation.isPending}
          className="flex-1 rounded-md bg-blue-600 px-4 py-2.5 font-semibold text-white disabled:opacity-60"
        >
          {updateMutation.isPending ? "저장 중..." : "저장"}
        </button>
      </div>
    </form>
  );
}
