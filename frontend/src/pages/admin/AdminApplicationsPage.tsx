import { useState, type ReactNode } from "react";
import { Navigate, useNavigate, useParams, useSearchParams } from "react-router";
import type { AdminApplication, CohortApplications, ReviewResult } from "../../api/admin";
import type { ApplicationStatus } from "../../api/applications";
import { ApiError, errorMessage } from "../../api/client";
import { ErrorState, LoadingState } from "../../components/QueryState";
import { useAdminCohorts, useCohortApplications, useReviewApplication } from "../../hooks/useAdmin";
import { APPLICATION_STATUS_LABEL, CHANNEL_LABEL } from "../../utils/application";
import { formatDate } from "../../utils/course";
import { formatPhone } from "../../utils/member";
import NotFoundPage from "../NotFoundPage";

// A-04 지원자 심사 (FR-REV-01~04). 원본 시안: docs/design/stitch/a_04_admin_cohorts_id_applications/code.html
// - 경로: /admin/cohorts/{기수 id}/applications. 사이드바의 /admin/applications는 모집 중인 기수로 바로 보낸다.
// - 심사는 한 명씩 한다 (2026-12-02 결정). 시안의 체크박스·"선택 합격/불합격" 일괄 버튼은 만들지 않았다.
// - 상태 탭은 주소의 ?status=로 기억해서, 새로고침하거나 주소를 공유해도 같은 탭이 열린다.

/** 상태 탭. 시안의 다섯 개 탭 + 취소·만료 등은 "전체"에서 본다. */
const TABS: { status?: ApplicationStatus; label: string }[] = [
  { label: "전체" },
  { status: "SUBMITTED", label: "심사중" },
  { status: "ACCEPTED", label: "합격·결제대기" },
  { status: "CONFIRMED", label: "수강 확정" },
  { status: "REJECTED", label: "불합격" },
];

const isTabStatus = (value: string | null): value is ApplicationStatus =>
  TABS.some((tab) => tab.status === value);

/** 사이드바 "지원자 심사" (/admin/applications): 모집 중인 기수 → 없으면 가장 최근 기수의 심사 화면으로 보낸다. */
export function AdminApplicationsEntry() {
  const cohorts = useAdminCohorts({});

  if (cohorts.isPending) return <PageShell><LoadingState label="기수 목록을 불러오는 중이에요." /></PageShell>;
  if (cohorts.isError) return <PageShell><ErrorState error={cohorts.error} onRetry={() => cohorts.refetch()} /></PageShell>;

  const target = cohorts.data.find((c) => c.status === "RECRUITING") ?? cohorts.data[cohorts.data.length - 1];
  if (!target) {
    return (
      <PageShell>
        <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">지원자 심사</h1>
        <p className="font-body text-body text-ink-muted">등록된 기수가 없어요. 기수 관리에서 먼저 기수를 등록해 주세요.</p>
      </PageShell>
    );
  }
  return <Navigate to={`/admin/cohorts/${target.id}/applications`} replace />;
}

export default function AdminApplicationsPage() {
  const cohortId = Number(useParams().cohortId);
  const [searchParams, setSearchParams] = useSearchParams();
  const statusParam = searchParams.get("status");
  const status = isTabStatus(statusParam) ? statusParam : undefined;

  const query = useCohortApplications(cohortId, status);
  const [selectedId, setSelectedId] = useState<number | null>(null);

  if (!Number.isInteger(cohortId) || cohortId <= 0) return <NotFoundPage />;
  if (query.isError) {
    if (query.error instanceof ApiError && query.error.status === 404) return <NotFoundPage />;
    return <PageShell><ErrorState error={query.error} onRetry={() => query.refetch()} /></PageShell>;
  }
  if (query.isPending) return <PageShell><LoadingState label="지원자 목록을 불러오는 중이에요." /></PageShell>;

  const { cohort, counts, applications } = query.data;
  // 고른 지원서가 지금 탭에 없으면(탭을 바꿨거나 심사 후 다른 탭으로 옮겨 간 경우) 상세를 비운다.
  const selected = applications.find((a) => a.id === selectedId) ?? null;

  const changeTab = (next?: ApplicationStatus) => {
    setSearchParams(next ? { status: next } : {}, { replace: true });
  };

  return (
    <PageShell>
      <div className="flex flex-col md:flex-row md:items-end justify-between gap-md">
        <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">
          지원자 심사 · {cohort.courseTitle} {cohort.generation}기
        </h1>
        <CohortSelect cohortId={cohortId} />
      </div>

      {cohort.status === "CANCELED" && (
        <p role="status" className="bg-canvas border border-hairline rounded-md p-md font-body text-body-sm text-ink">
          최소 개강 인원에 미치지 못해 폐강된 기수예요. 더 심사할 수 없고, 수강 확정자는 전액 환불돼요.
        </p>
      )}

      {/* 1. 기수 현황 */}
      <Summary data={query.data} />

      {/* 2. 상태 탭 */}
      <div role="tablist" aria-label="지원 상태 필터" className="inline-flex flex-wrap items-center gap-xs bg-surface-2 p-xxs rounded-pill w-fit">
        {TABS.map((tab) => {
          const active = tab.status === status;
          const count = tab.status ? counts[tab.status] : Object.values(counts).reduce((a, b) => a + b, 0);
          return (
            <button
              key={tab.label}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => changeTab(tab.status)}
              className={`font-button text-button px-md py-xs rounded-pill ${active ? "bg-surface-1 text-ink" : "text-ink-muted hover:text-ink"}`}
            >
              {tab.label} <span className="tabular-nums">{count}</span>
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-xl items-start">
        {/* 3. 지원자 목록: 줄을 누르면 오른쪽에 지원서가 열린다. */}
        <section className="lg:col-span-7 bg-surface-1 border border-hairline rounded-xl flex flex-col overflow-hidden">
          {applications.length === 0 ? (
            <p className="font-body text-body-sm text-ink-muted p-lg text-center">
              {status ? `${APPLICATION_STATUS_LABEL[status]} 상태의 지원자가 없어요.` : "아직 지원자가 없어요."}
            </p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse whitespace-nowrap">
                <thead>
                  <tr className="border-b border-hairline bg-canvas">
                    <th className="px-md py-sm font-caption text-caption text-ink-muted">이름</th>
                    <th className="px-md py-sm font-caption text-caption text-ink-muted">이메일</th>
                    <th className="px-md py-sm font-caption text-caption text-ink-muted">지원일</th>
                    <th className="px-md py-sm font-caption text-caption text-ink-muted">상태</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-hairline-soft">
                  {applications.map((a) => (
                    <tr
                      key={a.id}
                      onClick={() => setSelectedId(a.id)}
                      className={`cursor-pointer ${a.id === selectedId ? "bg-surface-2" : "hover:bg-canvas"}`}
                    >
                      <td className="px-md py-md font-body text-body-sm text-ink">
                        {/* 표의 줄은 키보드로 고를 수 없어서 이름을 버튼으로 둔다. */}
                        <button type="button" onClick={() => setSelectedId(a.id)} className="text-left hover:underline underline-offset-4">
                          {a.applicant.name}
                        </button>
                      </td>
                      <td className="px-md py-md font-mono text-mono text-ink-muted">{a.applicant.email}</td>
                      <td className="px-md py-md font-body text-body-sm text-ink-muted tabular-nums">{formatDate(a.appliedAt)}</td>
                      <td className="px-md py-md font-caption text-caption text-ink">{APPLICATION_STATUS_LABEL[a.status]}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* 4. 지원서 상세 */}
        <section className="lg:col-span-5 bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-lg">
          {selected ? (
            <ApplicationDetail key={selected.id} application={selected} cohortId={cohortId} />
          ) : (
            <p className="font-body text-body-sm text-ink-muted text-center py-lg">목록에서 지원자를 고르면 지원서가 열려요.</p>
          )}
        </section>
      </div>
    </PageShell>
  );
}

function PageShell({ children }: { children: ReactNode }) {
  return <main className="flex-1 p-md md:p-xl flex flex-col gap-xl min-w-0">{children}</main>;
}

/** 다른 기수의 심사 화면으로 옮겨 간다. */
function CohortSelect({ cohortId }: { cohortId: number }) {
  const cohorts = useAdminCohorts({});
  const navigate = useNavigate();
  if (!cohorts.data) return null;

  return (
    <label className="flex items-center gap-xs font-caption text-caption text-ink-muted">
      기수
      <select
        value={cohortId}
        onChange={(e) => navigate(`/admin/cohorts/${e.target.value}/applications`)}
        className="bg-surface-1 border border-hairline rounded-md px-sm py-xs min-h-10 font-body text-body-sm text-ink focus:border-ink focus:ring-0"
      >
        {cohorts.data.map((c) => (
          <option key={c.id} value={c.id}>
            {c.courseTitle} {c.generation}기
          </option>
        ))}
      </select>
    </label>
  );
}

function Summary({ data: { cohort, counts } }: { data: CohortApplications }) {
  const items = [
    // 찬 자리: 결제 중(선점) + 결제 완료. 합격자는 정원보다 많을 수 있다 (FR-REV-04, 자리는 결제 때 잡는다).
    { label: "찬 자리 / 정원", value: `${cohort.reservedCount} / ${cohort.capacity}` },
    { label: "합격 · 결제대기", value: String(counts.ACCEPTED) },
    { label: "심사 대기", value: String(counts.SUBMITTED) },
  ];
  return (
    <section className="grid grid-cols-3 gap-sm md:gap-md">
      {items.map((item) => (
        <div key={item.label} className="bg-surface-1 border border-hairline rounded-lg p-md md:p-lg flex flex-col gap-xxs">
          <span className="font-caption text-caption text-ink-muted">{item.label}</span>
          <span className="font-headline text-card-title md:text-headline text-ink tabular-nums whitespace-nowrap">{item.value}</span>
        </div>
      ))}
    </section>
  );
}

function ApplicationDetail({ application, cohortId }: { application: AdminApplication; cohortId: number }) {
  const review = useReviewApplication(cohortId);
  const { applicant, answers, status } = application;

  const submit = (result: ReviewResult) => {
    const question =
      result === "ACCEPTED"
        ? `${applicant.name}님을 합격 처리할까요? 72시간 안에 결제하도록 안내 메일이 나갑니다.`
        : `${applicant.name}님을 불합격 처리할까요? 결과 안내 메일이 나갑니다.`;
    if (!window.confirm(question)) return;
    review.mutate({ applicationId: application.id, result });
  };

  return (
    <>
      <div className="flex items-center justify-between gap-sm pb-sm border-b border-hairline-soft">
        <h2 className="font-card text-card-title text-ink">{applicant.name} · 지원서 상세</h2>
        <span className="font-caption text-caption bg-surface-2 text-ink px-xs py-xxs rounded-xs whitespace-nowrap">
          {APPLICATION_STATUS_LABEL[status]}
        </span>
      </div>

      <dl className="flex flex-col gap-md">
        <Item label="연락처 · 유입 경로">
          <span className="tabular-nums">{formatPhone(applicant.phone)}</span>
          {" · "}
          {answers.channel ? CHANNEL_LABEL[answers.channel] : "선택 안 함"}
        </Item>
        <Item label="이메일">{applicant.email}</Item>
        <Item label="지원 동기">
          <span className="whitespace-pre-wrap">{answers.motivation}</span>
        </Item>
        <Item label="관련 경험">
          <span className="whitespace-pre-wrap">{answers.experience ?? "작성하지 않음"}</span>
        </Item>
        {application.paymentDueAt && (
          <Item label="결제 기한">
            <span className="tabular-nums">{application.paymentDueAt.replace("T", " ").slice(0, 16)}</span>
          </Item>
        )}
      </dl>

      {status === "SUBMITTED" ? (
        <div className="flex flex-col gap-xs pt-md border-t border-hairline-soft">
          <div className="flex items-center gap-sm">
            <button
              type="button"
              onClick={() => submit("ACCEPTED")}
              disabled={review.isPending}
              className="flex-1 inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90 disabled:opacity-60 disabled:cursor-not-allowed"
            >
              <span>합격 (72시간 결제 안내)</span>
            </button>
            <button
              type="button"
              onClick={() => submit("REJECTED")}
              disabled={review.isPending}
              className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2 disabled:opacity-60 disabled:cursor-not-allowed"
            >
              <span>불합격</span>
            </button>
          </div>
          {review.isError && (
            <p role="alert" className="font-body text-body-sm text-semantic-error">{errorMessage(review.error)}</p>
          )}
        </div>
      ) : (
        <p className="font-caption text-caption text-ink-muted pt-md border-t border-hairline-soft">
          {application.reviewedAt ? `${formatDate(application.reviewedAt)}에 심사했어요. ` : ""}
          심사중인 지원서만 합격·불합격을 정할 수 있어요.
        </p>
      )}
    </>
  );
}

function Item({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-xxs">
      <dt className="font-caption text-caption text-ink-muted">{label}</dt>
      <dd className="font-body text-body-sm text-ink text-pretty">{children}</dd>
    </div>
  );
}
