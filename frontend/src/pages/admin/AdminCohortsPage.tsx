import { useState, type FormEvent } from "react";
import { Link } from "react-router";
import type { AdminCohort, CohortInput } from "../../api/admin";
import { errorMessage } from "../../api/client";
import type { CohortStatus } from "../../api/courses";
import { Field, FormMessage, inputClass, primaryButtonClass, secondaryButtonClass } from "../../components/AdminForm";
import { ErrorState, LoadingState } from "../../components/QueryState";
import { useAdminCohorts, useAdminCourses, useChangeCohortStatus, useSaveCohort } from "../../hooks/useAdmin";
import { COHORT_STATUS_LABEL, FUNDING_LABEL, formatDate, formatPrice } from "../../utils/course";

// A-03 기수 관리. 원본 시안: docs/design/stitch/a_03_admin_cohorts/code.html
// 상태는 한 단계씩만 앞으로 바꿀 수 있다: 모집예정 → 모집중 → 모집 마감 → 교육 진행중 → 교육 종료 (docs/api.md)

const STATUSES: CohortStatus[] = ["SCHEDULED", "RECRUITING", "CLOSED", "IN_PROGRESS", "FINISHED", "CANCELED"];

/** 폼 입력값. 입력칸은 글자로 다루고 저장할 때 숫자·시각으로 바꾼다. */
type CohortForm = {
  courseId: string;
  generation: string;
  recruitStart: string;
  recruitEnd: string;
  startDate: string;
  endDate: string;
  capacity: string;
  minCapacity: string;
  price: string;
  /** 얼리버드는 선택. 가격과 마감일을 둘 다 비우면 얼리버드 없음 */
  earlyBirdPrice: string;
  earlyBirdEnd: string;
};

const EMPTY_FORM: CohortForm = {
  courseId: "",
  generation: "",
  recruitStart: "",
  recruitEnd: "",
  startDate: "",
  endDate: "",
  capacity: "30",
  minCapacity: "10",
  price: "",
  earlyBirdPrice: "",
  earlyBirdEnd: "",
};

const toForm = (c: AdminCohort): CohortForm => ({
  courseId: String(c.courseId),
  generation: String(c.generation),
  recruitStart: c.recruitStartAt.slice(0, 10),
  recruitEnd: c.recruitEndAt.slice(0, 10),
  startDate: c.startDate,
  endDate: c.endDate,
  capacity: String(c.capacity),
  minCapacity: String(c.minCapacity),
  price: String(c.price),
  earlyBirdPrice: c.earlyBirdPrice === null ? "" : String(c.earlyBirdPrice),
  earlyBirdEnd: c.earlyBirdEndAt ? c.earlyBirdEndAt.slice(0, 10) : "",
});

/** 빈 칸은 백엔드가 "입력해 주세요"로 알려 주도록 null로 보낸다. */
const toNumber = (value: string) => (value.trim() === "" ? null : Number(value.replace(/,/g, "")));
const orNull = (value: string) => (value === "" ? null : value);

/** 모집은 시작일 00:00:00부터 마감일 23:59:59까지, 얼리버드는 마감일 23:59:59까지 (서울 시각) */
const toInput = (f: CohortForm) =>
  ({
    courseId: toNumber(f.courseId),
    generation: toNumber(f.generation),
    recruitStartAt: f.recruitStart ? `${f.recruitStart}T00:00:00` : null,
    recruitEndAt: f.recruitEnd ? `${f.recruitEnd}T23:59:59` : null,
    startDate: orNull(f.startDate),
    endDate: orNull(f.endDate),
    capacity: toNumber(f.capacity),
    minCapacity: toNumber(f.minCapacity),
    price: toNumber(f.price),
    earlyBirdPrice: toNumber(f.earlyBirdPrice),
    earlyBirdEndAt: f.earlyBirdEnd ? `${f.earlyBirdEnd}T23:59:59` : null,
  }) as CohortInput;

/** "new"는 새 기수 등록, 기수 객체는 그 기수 수정 */
type Selection = "new" | AdminCohort;

export default function AdminCohortsPage() {
  const [courseFilter, setCourseFilter] = useState<number | undefined>(undefined);
  const [statusFilter, setStatusFilter] = useState<CohortStatus | undefined>(undefined);
  const [selection, setSelection] = useState<Selection>("new");
  const [notice, setNotice] = useState<string | null>(null);

  const courses = useAdminCourses();
  const cohorts = useAdminCohorts({ courseId: courseFilter, status: statusFilter });
  const changeStatus = useChangeCohortStatus();

  const select = (next: Selection) => {
    setSelection(next);
    setNotice(null);
  };

  const moveToNextStatus = (cohort: AdminCohort) => {
    if (!cohort.nextStatus) return;
    const next = cohort.nextStatus;
    const ok = window.confirm(
      `${cohort.courseTitle} ${cohort.generation}기를 '${COHORT_STATUS_LABEL[next]}'(으)로 바꿀까요? 되돌릴 수 없어요.`,
    );
    if (ok) changeStatus.mutate({ cohortId: cohort.id, status: next });
  };

  const editingId = selection === "new" ? null : selection.id;

  return (
    <main className="flex-1 p-md md:p-xl flex flex-col gap-xl min-w-0">
      <div className="flex items-center justify-between">
        <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">기수 관리</h1>
        <button type="button" onClick={() => select("new")} className={primaryButtonClass}>
          기수 등록
        </button>
      </div>

      {/* 1. 필터 */}
      <div className="flex flex-wrap items-center gap-sm">
        <select
          aria-label="과정 필터"
          value={courseFilter ?? ""}
          onChange={(e) => setCourseFilter(e.target.value ? Number(e.target.value) : undefined)}
          className="bg-surface-1 border border-hairline rounded-md px-sm py-xs min-h-10 font-body text-body-sm text-ink"
        >
          <option value="">전체 과정</option>
          {courses.data?.map((c) => (
            <option key={c.id} value={c.id}>
              {c.title}
            </option>
          ))}
        </select>
        <select
          aria-label="상태 필터"
          value={statusFilter ?? ""}
          onChange={(e) => setStatusFilter((e.target.value || undefined) as CohortStatus | undefined)}
          className="bg-surface-1 border border-hairline rounded-md px-sm py-xs min-h-10 font-body text-body-sm text-ink"
        >
          <option value="">전체 상태</option>
          {STATUSES.map((s) => (
            <option key={s} value={s}>
              {COHORT_STATUS_LABEL[s]}
            </option>
          ))}
        </select>
      </div>

      {changeStatus.isError && <FormMessage error={errorMessage(changeStatus.error)} />}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-xl items-start">
        {/* 2. 기수 목록 */}
        <section className="lg:col-span-7 bg-surface-1 border border-hairline rounded-xl overflow-x-auto">
          {cohorts.isPending ? (
            <LoadingState label="기수 목록을 불러오는 중이에요." />
          ) : cohorts.isError ? (
            <ErrorState error={cohorts.error} onRetry={() => cohorts.refetch()} />
          ) : cohorts.data.length === 0 ? (
            <p className="font-body text-body-sm text-ink-muted p-lg text-center">조건에 맞는 기수가 없어요.</p>
          ) : (
            <table className="w-full text-left border-collapse whitespace-nowrap">
              <thead>
                <tr className="border-b border-hairline bg-canvas">
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">과정·기수</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">모집 기간</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">정원/최소</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">찬 자리</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">가격</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted">상태</th>
                  <th className="px-md py-sm font-caption text-caption text-ink-muted text-right">관리</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline-soft">
                {cohorts.data.map((c) => (
                  <tr key={c.id} className={editingId === c.id ? "bg-canvas" : undefined}>
                    <td className="px-md py-md font-body text-body-sm text-ink">
                      {c.courseTitle} {c.generation}기
                    </td>
                    <td className="px-md py-md font-body text-body-sm text-ink-muted tabular-nums">
                      {formatDate(c.recruitStartAt).slice(5)}~{formatDate(c.recruitEndAt).slice(5)}
                    </td>
                    <td className="px-md py-md font-body text-body-sm text-ink tabular-nums">
                      {c.capacity} / {c.minCapacity}
                    </td>
                    <td className="px-md py-md font-body text-body-sm text-ink tabular-nums">{c.reservedCount}</td>
                    <td className="px-md py-md font-body text-body-sm text-ink tabular-nums">
                      {formatPrice(c.price)}
                      {c.earlyBirdPrice !== null && c.earlyBirdEndAt && (
                        <span className="block font-caption text-caption text-ink-muted">
                          얼리버드 {formatPrice(c.earlyBirdPrice)} · ~{formatDate(c.earlyBirdEndAt).slice(5)}
                        </span>
                      )}
                    </td>
                    <td className={`px-md py-md font-caption text-caption ${c.status === "RECRUITING" ? "text-ink" : "text-ink-muted"}`}>
                      {COHORT_STATUS_LABEL[c.status]}
                    </td>
                    <td className="px-md py-md text-right">
                      <span className="inline-flex items-center gap-sm">
                        {c.nextStatus && (
                          <button
                            type="button"
                            onClick={() => moveToNextStatus(c)}
                            disabled={changeStatus.isPending}
                            className="font-caption text-caption text-ink-muted hover:text-ink whitespace-nowrap disabled:opacity-50"
                          >
                            → {COHORT_STATUS_LABEL[c.nextStatus]}
                          </button>
                        )}
                        <Link to={`/admin/cohorts/${c.id}/applications`} className="font-caption text-caption text-ink underline whitespace-nowrap">
                          지원자
                        </Link>
                        <button type="button" onClick={() => select(c)} className="font-caption text-caption text-ink underline whitespace-nowrap">
                          수정
                        </button>
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>

        {/* 3. 기수 등록·수정 폼 */}
        <section className="lg:col-span-5 bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-md">
          <h2 className="font-card text-card-title text-ink">{selection === "new" ? "기수 등록" : "기수 수정"}</h2>
          <CohortFormView
            // key: 다른 기수를 고르면 폼을 새로 시작한다
            key={editingId ?? "new"}
            cohortId={editingId}
            initial={selection === "new" ? { ...EMPTY_FORM, courseId: courseFilter ? String(courseFilter) : "" } : toForm(selection)}
            courses={courses.data ?? []}
            notice={notice}
            onSaved={(saved) => {
              setSelection(saved);
              setNotice(selection === "new" ? "기수를 등록했어요. 모집을 시작하려면 목록에서 상태를 바꿔 주세요." : "저장했어요.");
            }}
            onCancel={() => select("new")}
          />
        </section>
      </div>
    </main>
  );
}

function CohortFormView({
  cohortId,
  initial,
  courses,
  notice,
  onSaved,
  onCancel,
}: {
  cohortId: number | null;
  initial: CohortForm;
  courses: { id: number; title: string }[];
  notice: string | null;
  onSaved: (saved: AdminCohort) => void;
  onCancel: () => void;
}) {
  const [form, setForm] = useState<CohortForm>(initial);
  const save = useSaveCohort();
  const set = <K extends keyof CohortForm>(key: K, value: CohortForm[K]) => setForm((prev) => ({ ...prev, [key]: value }));

  const submit = (e: FormEvent) => {
    e.preventDefault();
    save.mutate({ cohortId, input: toInput(form) }, { onSuccess: onSaved });
  };

  const numberInput = (key: "generation" | "capacity" | "minCapacity" | "price" | "earlyBirdPrice", id: string) => (
    <input id={id} type="number" min={0} value={form[key]} onChange={(e) => set(key, e.target.value)} className={`${inputClass} tabular-nums`} />
  );
  const dateInput = (key: "recruitStart" | "recruitEnd" | "startDate" | "endDate" | "earlyBirdEnd", id: string) => (
    <input id={id} type="date" value={form[key]} onChange={(e) => set(key, e.target.value)} className={`${inputClass} tabular-nums`} />
  );

  return (
    <form onSubmit={submit} className="flex flex-col gap-md" noValidate>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="cohort-course" label="과정" required>
          <select
            id="cohort-course"
            value={form.courseId}
            onChange={(e) => set("courseId", e.target.value)}
            // 기수의 과정은 바꿀 수 없다 (다른 과정이면 새로 등록)
            disabled={cohortId !== null}
            className={`${inputClass} disabled:bg-surface-2 disabled:text-ink-muted`}
          >
            <option value="">과정 선택</option>
            {courses.map((c) => (
              <option key={c.id} value={c.id}>
                {c.title}
              </option>
            ))}
          </select>
        </Field>
        <Field id="cohort-generation" label="기수 번호" required>
          {numberInput("generation", "cohort-generation")}
        </Field>
      </div>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="cohort-recruit-start" label="모집 시작일" required>
          {dateInput("recruitStart", "cohort-recruit-start")}
        </Field>
        <Field id="cohort-recruit-end" label="모집 마감일" required>
          {dateInput("recruitEnd", "cohort-recruit-end")}
        </Field>
      </div>
      <p className="-mt-xs font-caption text-caption text-ink-muted">모집은 시작일 00:00부터 마감일 23:59까지예요.</p>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="cohort-start" label="개강일" required>
          {dateInput("startDate", "cohort-start")}
        </Field>
        <Field id="cohort-end" label="종강일" required>
          {dateInput("endDate", "cohort-end")}
        </Field>
      </div>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="cohort-capacity" label="정원" required>
          {numberInput("capacity", "cohort-capacity")}
        </Field>
        <Field id="cohort-min-capacity" label="최소 개강 인원" required>
          {numberInput("minCapacity", "cohort-min-capacity")}
        </Field>
      </div>
      <Field id="cohort-price" label="가격(원)" required>
        {numberInput("price", "cohort-price")}
      </Field>
      <p className="-mt-xs font-caption text-caption text-ink-muted">모든 기수는 {FUNDING_LABEL} 과정으로 운영돼요.</p>
      <div className="grid grid-cols-2 gap-sm">
        <Field id="cohort-early-bird-price" label="얼리버드 가격(원)">
          {numberInput("earlyBirdPrice", "cohort-early-bird-price")}
        </Field>
        <Field id="cohort-early-bird-end" label="얼리버드 마감일">
          {dateInput("earlyBirdEnd", "cohort-early-bird-end")}
        </Field>
      </div>
      <p className="-mt-xs font-caption text-caption text-ink-muted">
        선택 사항이에요. 마감일 23:59까지 결제를 시작하면 얼리버드 가격이 적용돼요. 없으면 두 칸 모두 비워 주세요.
      </p>

      <FormMessage error={save.isError ? errorMessage(save.error) : null} success={save.isPending ? null : notice} />

      <div className="flex items-center gap-sm pt-sm border-t border-hairline-soft">
        <button type="submit" disabled={save.isPending} className={`flex-1 ${primaryButtonClass}`}>
          {save.isPending ? "저장하는 중…" : "저장"}
        </button>
        <button type="button" onClick={onCancel} className={secondaryButtonClass}>
          취소
        </button>
      </div>
    </form>
  );
}
