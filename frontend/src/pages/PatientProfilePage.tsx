import { useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router";
import { getApiErrorMessage } from "../api/apiError";
import { LoadingScreen } from "../components/LoadingScreen";
import { QueryError } from "../components/QueryError";
import {
  usePatientProfileQuery,
  useUpdatePatientProfileMutation,
} from "../features/patients/patientProfileQueries";
import type { PatientProfileUpdateRequest } from "../types/patient";
import { WITHDRAW_PATH } from "../routes/routePaths";

const EMPTY_FORM: PatientProfileUpdateRequest = {
  name: "",
  birth: "",
  gender: "MALE",
  phone: "",
};

export function PatientProfilePage() {
  const profileQuery = usePatientProfileQuery();
  const updateMutation = useUpdatePatientProfileMutation();
  const [form, setForm] = useState(EMPTY_FORM);
  const [validationMessage, setValidationMessage] = useState("");

  useEffect(() => {
    if (!profileQuery.data) return;
    const { name, birth, gender, phone } = profileQuery.data;
    setForm({ name, birth, gender, phone });
  }, [profileQuery.data]);

  if (profileQuery.isPending) return <LoadingScreen />;
  if (profileQuery.isError)
    return (
      <QueryError
        error={profileQuery.error}
        onRetry={() => profileQuery.refetch()}
      />
    );

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const request = {
      ...form,
      name: form.name.trim(),
      phone: form.phone.trim(),
    };

    if (!request.name) {
      setValidationMessage("이름을 입력해 주세요.");
      return;
    }
    // 회원가입과 같은 규칙 - 하이픈은 선택이며 서버에서 숫자만 저장한다
    if (!/^\d{3}-?\d{3,4}-?\d{4}$/.test(request.phone)) {
      setValidationMessage(
        "전화번호 형식이 올바르지 않습니다. (예: 010-1234-5678)",
      );
      return;
    }

    setValidationMessage("");
    updateMutation.mutate(request);
  };

  return (
    <section className="mx-auto max-w-2xl rounded-xl border border-slate-200 bg-white p-8 shadow-sm">
      <h1 className="mt-2 text-2xl font-bold">내 프로필</h1>

      <form className="mt-8 space-y-5" onSubmit={handleSubmit}>
        <div>
          <label
            htmlFor="patientName"
            className="mb-2 block text-sm font-medium text-slate-700"
          >
            이름
          </label>
          <input
            id="patientName"
            required
            value={form.name}
            onChange={(event) => setForm({ ...form, name: event.target.value })}
            className="w-full rounded-md border border-slate-300 px-3 py-2.5 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100"
          />
        </div>
        <div>
          <label
            htmlFor="patientBirth"
            className="mb-2 block text-sm font-medium text-slate-700"
          >
            생년월일
          </label>
          <input
            id="patientBirth"
            type="date"
            required
            value={form.birth}
            onChange={(event) =>
              setForm({ ...form, birth: event.target.value })
            }
            className="w-full rounded-md border border-slate-300 px-3 py-2.5 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100"
          />
        </div>
        <fieldset>
          <legend className="mb-2 text-sm font-medium text-slate-700">
            성별
          </legend>
          <div className="flex gap-5">
            <label className="flex items-center gap-2 text-sm">
              <input
                type="radio"
                name="gender"
                value="MALE"
                checked={form.gender === "MALE"}
                onChange={() => setForm({ ...form, gender: "MALE" })}
              />
              남성
            </label>
            <label className="flex items-center gap-2 text-sm">
              <input
                type="radio"
                name="gender"
                value="FEMALE"
                checked={form.gender === "FEMALE"}
                onChange={() => setForm({ ...form, gender: "FEMALE" })}
              />
              여성
            </label>
          </div>
        </fieldset>
        <div>
          <label
            htmlFor="patientPhone"
            className="mb-2 block text-sm font-medium text-slate-700"
          >
            전화번호
          </label>
          <input
            id="patientPhone"
            type="tel"
            required
            pattern="\d{3}-?\d{3,4}-?\d{4}"
            placeholder="010-1234-5678"
            value={form.phone}
            onChange={(event) =>
              setForm({ ...form, phone: event.target.value })
            }
            className="w-full rounded-md border border-slate-300 px-3 py-2.5 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100"
          />
          <p className="mt-1 text-xs text-slate-500">
            하이픈(-)은 넣어도 되고 빼도 됩니다.
          </p>
        </div>
        {(validationMessage || updateMutation.isError) && (
          <p
            role="alert"
            className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700"
          >
            {validationMessage || getApiErrorMessage(updateMutation.error)}
          </p>
        )}
        {updateMutation.isSuccess && (
          <p
            role="status"
            className="rounded-md bg-green-50 px-3 py-2 text-sm text-green-700"
          >
            프로필이 수정되었습니다.
          </p>
        )}
        <button
          type="submit"
          disabled={updateMutation.isPending}
          className="w-full rounded-md bg-blue-600 px-4 py-2.5 font-semibold text-white hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {updateMutation.isPending ? "저장 중..." : "프로필 저장"}
        </button>
      </form>
      <div className="mt-8 border-t border-slate-200 pt-6">
        <Link
          to={WITHDRAW_PATH}
          className="inline-flex rounded-md border border-red-300 px-4 py-2.5 text-sm font-semibold text-red-700 hover:bg-red-50"
        >
          회원 탈퇴
        </Link>
      </div>
    </section>
  );
}
