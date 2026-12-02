import { Link, useParams } from "react-router";
import { ApiError } from "../api/client";
import { ErrorState, LoadingState } from "../components/QueryState";
import { useApplication } from "../hooks/useApplications";
import { formatDate } from "../utils/course";
import NotFoundPage from "./NotFoundPage";

// U-06 지원 완료. 원본 시안: docs/design/stitch/u_06_applications_id_done/code.html
// 지원서 작성 화면에서 넘어올 때는 받아 둔 지원서를 바로 쓰고, 주소로 직접 들어오면 서버에서 받는다.
// 다른 회원의 지원서(403)나 없는 지원서(404)는 "찾을 수 없음" 화면을 보여 준다.

const STEPS = ["지원 완료", "서류 심사", "합격 발표", "결제", "수강 확정"];

export default function ApplyDonePage() {
  const applicationId = Number(useParams().applicationId);
  const { data: application, isPending, isError, error, refetch } = useApplication(applicationId);

  if (!Number.isInteger(applicationId) || applicationId <= 0) return <NotFoundPage />;
  if (isError) {
    if (error instanceof ApiError && (error.status === 403 || error.status === 404)) return <NotFoundPage />;
    return (
      <main className="flex-1 max-w-3xl w-full mx-auto px-lg py-xxl">
        <ErrorState error={error} onRetry={() => refetch()} />
      </main>
    );
  }
  if (isPending) {
    return (
      <main className="flex-1 max-w-3xl w-full mx-auto px-lg py-xxl">
        <LoadingState label="지원서를 불러오는 중이에요." />
      </main>
    );
  }

  return (
    <main className="flex-1 max-w-3xl w-full mx-auto px-lg py-xxl flex flex-col gap-xl justify-center">
      <section className="bg-surface-1 border border-hairline rounded-xl p-xl md:p-xxl flex flex-col gap-xl">
        {/* 1. 완료 메시지 */}
        <div className="flex flex-col gap-sm">
          <div className="w-10 h-10 rounded-full bg-primary text-on-primary inline-flex items-center justify-center">
            <span className="material-symbols-outlined text-subhead" aria-hidden="true">check</span>
          </div>
          <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">지원이 완료되었습니다</h1>
          <p className="font-body text-body-lg text-ink-muted">
            서류 심사 결과는 등록된 이메일과 마이페이지에서 안내합니다.
          </p>
        </div>

        {/* 2. 지원 요약 */}
        <div className="bg-canvas border border-hairline-soft rounded-lg p-lg grid grid-cols-1 md:grid-cols-3 gap-md">
          <div className="flex flex-col gap-xxs">
            <span className="font-caption text-caption text-ink-muted">지원 과정</span>
            <span className="font-button text-button text-ink">{application.course.title}</span>
          </div>
          <div className="flex flex-col gap-xxs">
            <span className="font-caption text-caption text-ink-muted">지원 기수</span>
            <span className="font-button text-button text-ink">{application.cohort.generation}기</span>
          </div>
          <div className="flex flex-col gap-xxs">
            <span className="font-caption text-caption text-ink-muted">지원일</span>
            <span className="font-button text-button text-ink tabular-nums">{formatDate(application.appliedAt)}</span>
          </div>
        </div>

        {/* 3. 진행 단계: 이 화면은 지원 직후에 보므로 첫 단계만 강조한다. 이후 상태는 마이페이지에서 확인한다. */}
        <div className="flex flex-col gap-sm">
          <span className="font-eyebrow text-eyebrow text-ink-muted">선발 진행 단계</span>
          <ol className="grid grid-cols-5 gap-xs">
            {STEPS.map((step, index) => (
              <li
                key={step}
                className={
                  index === 0
                    ? "bg-primary text-on-primary rounded-md p-sm flex flex-col gap-xxs"
                    : "bg-canvas border border-hairline rounded-md p-sm flex flex-col gap-xxs"
                }
              >
                <span className={`font-mono text-mono ${index === 0 ? "opacity-80" : "text-ink-muted"}`}>
                  {String(index + 1).padStart(2, "0")}
                </span>
                <span className={`font-caption text-caption ${index === 0 ? "" : "text-ink-muted"}`}>{step}</span>
              </li>
            ))}
          </ol>
        </div>

        {/* 4. 버튼 */}
        <div className="flex flex-wrap items-center gap-sm pt-sm border-t border-hairline-soft">
          <Link to="/my" className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90">
            <span>지원 현황 보기</span>
          </Link>
          <Link to="/" className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2">
            <span>메인으로</span>
          </Link>
        </div>
      </section>
    </main>
  );
}
