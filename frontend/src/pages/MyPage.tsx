import { useEffect, useState } from "react";
import { Link, useLocation } from "react-router";
import type { Application } from "../api/applications";
import { errorMessage } from "../api/client";
import PaymentHistory from "../components/PaymentHistory";
import ProfileForm from "../components/ProfileForm";
import { ErrorState, LoadingState } from "../components/QueryState";
import { useCancelApplication, useMyApplications } from "../hooks/useApplications";
import { useAuth } from "../hooks/useAuth";
import {
  applicationLabel,
  formatRemaining,
  isClosedByCohortCancel,
  isFinished,
  seoulTimeToMillis,
} from "../utils/application";
import { formatDate } from "../utils/course";

// U-07 마이페이지. 원본 시안: docs/design/stitch/u_07_my/code.html
// 지원 현황(FR-APP-04), 결제·환불 내역(FR-RFD-01), 내 정보(FR-MEM-04)를 API와 연결했다.

export default function MyPage() {
  // RequireLogin 안에서만 열리므로 member는 항상 있다.
  const { member } = useAuth();
  useScrollToHash();

  return (
    <main className="flex-1 max-w-[1280px] w-full mx-auto px-lg py-xxl grid grid-cols-1 lg:grid-cols-12 gap-xxl items-start">
      {/* 1. 좌측 메뉴 */}
      <aside className="lg:col-span-3 bg-surface-1 border border-hairline rounded-xl p-md flex flex-col gap-xxs">
        <a href="#applications" className="bg-surface-2 text-ink font-button text-button px-md py-sm rounded-md">지원 현황</a>
        <a href="#payments" className="text-ink-muted font-button text-button px-md py-sm rounded-md hover:text-ink hover:bg-canvas">결제·환불 내역</a>
        <a href="#profile" className="text-ink-muted font-button text-button px-md py-sm rounded-md hover:text-ink hover:bg-canvas">내 정보</a>
      </aside>

      <div className="lg:col-span-9 flex flex-col gap-xxl">
        {/* 2. 지원 현황 */}
        <section id="applications" className="flex flex-col gap-lg scroll-mt-xxl">
          <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">지원 현황</h1>
          <ApplicationList />
        </section>

        {/* 3. 결제·환불 내역: 결제 완료 건에서 환불을 요청한다. */}
        <section id="payments" className="flex flex-col gap-lg scroll-mt-xxl">
          <h2 className="font-headline text-headline text-ink">결제·환불 내역</h2>
          <PaymentHistory />
        </section>

        {/* 4. 내 정보 (FR-MEM-04): 시안에는 메뉴만 있어서 회원가입 폼 모양을 따라 만들었다. */}
        <section id="profile" className="flex flex-col gap-lg scroll-mt-xxl">
          <h2 className="font-headline text-headline text-ink">내 정보</h2>
          {member && <ProfileForm member={member} />}
        </section>
      </div>
    </main>
  );
}

/**
 * 다른 화면에서 "/my#profile"처럼 들어오면 그 영역으로 스크롤한다.
 * (화면 안의 메뉴 링크는 브라우저가 처리하지만, 화면을 옮겨 올 때는 React Router가 스크롤하지 않는다)
 */
function useScrollToHash() {
  const { hash } = useLocation();
  useEffect(() => {
    if (hash) document.getElementById(hash.slice(1))?.scrollIntoView();
  }, [hash]);
}

function ApplicationList() {
  const { data: applications, isPending, isError, error, refetch } = useMyApplications();

  if (isPending) return <LoadingState label="지원 현황을 불러오는 중이에요." />;
  if (isError) return <ErrorState error={error} onRetry={() => refetch()} />;

  if (applications.length === 0) {
    return (
      <div className="bg-surface-1 border border-hairline rounded-lg p-xl flex flex-col items-start gap-md">
        <p className="font-body text-body text-ink-muted">아직 지원한 과정이 없어요.</p>
        <Link to="/courses" className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90">
          과정 둘러보기
        </Link>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-md">
      {applications.map((application) => (
        <ApplicationCard key={application.id} application={application} />
      ))}
    </div>
  );
}

/** 지원서 한 장. 상태에 따라 강조와 버튼이 달라진다 (시안의 네 가지 카드 모양). */
function ApplicationCard({ application }: { application: Application }) {
  const { id, status, course, cohort, appliedAt, paymentDueAt } = application;
  // 폐강된 기수의 심사중·합격 지원서는 끝난 지원서로 보여 주고 취소·결제 버튼을 숨긴다.
  const closedByCancel = isClosedByCohortCancel(application);
  const finished = isFinished(status) || closedByCancel;
  const accepted = status === "ACCEPTED" && !closedByCancel;

  const cardClass = finished
    ? "bg-surface-2 border border-hairline"
    : accepted
      ? "bg-surface-1 border border-ink"
      : "bg-surface-1 border border-hairline";

  return (
    <article className={`${cardClass} rounded-lg p-lg flex flex-col md:flex-row md:items-center justify-between gap-md`}>
      <div className="flex flex-col gap-xs">
        <div className="flex flex-wrap items-center gap-xs">
          <StatusBadge application={application} />
          <span className="font-caption text-caption text-ink-muted tabular-nums">지원일 {formatDate(appliedAt)}</span>
          {accepted && paymentDueAt && <PaymentCountdown dueAt={paymentDueAt} />}
        </div>
        <h2 className={`font-card text-card-title ${finished ? "text-ink-muted" : "text-ink"}`}>
          <Link to={`/courses/${course.id}`} className="hover:underline underline-offset-4">
            {course.title} {cohort.generation}기
          </Link>
        </h2>
      </div>

      {status === "SUBMITTED" && !closedByCancel && <CancelButton applicationId={id} />}
      {accepted && (
        <Link to={`/applications/${id}/pay`} className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90">
          <span>결제하기</span>
        </Link>
      )}
      {status === "CONFIRMED" && (
        <a href="#payments" className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2">
          <span>결제·환불 내역</span>
        </a>
      )}
    </article>
  );
}

function StatusBadge({ application }: { application: Application }) {
  const { status } = application;
  const label = applicationLabel(application);
  if (isFinished(status) || isClosedByCohortCancel(application)) {
    return <span className="font-caption text-caption bg-surface-1 text-ink-muted px-xs py-xxs rounded-xs">{label}</span>;
  }
  const dot = status === "ACCEPTED" ? "bg-accent" : status === "CONFIRMED" || status === "COMPLETED" ? "bg-semantic-success" : null;
  if (!dot) {
    return <span className="font-caption text-caption bg-surface-2 text-ink px-xs py-xxs rounded-xs">{label}</span>;
  }
  return (
    <span className="inline-flex items-center gap-xs bg-surface-2 text-ink px-xs py-xxs rounded-xs">
      <span className={`w-2 h-2 rounded-full ${dot}`} aria-hidden="true"></span>
      <span className="font-caption text-caption text-ink">{label}</span>
    </span>
  );
}

/** 결제 마감까지 남은 시간. 1초마다 다시 그린다. */
function PaymentCountdown({ dueAt }: { dueAt: string }) {
  const due = seoulTimeToMillis(dueAt);
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);

  if (now >= due) {
    return <span className="font-mono text-mono text-semantic-error">결제 기한이 지났어요</span>;
  }
  return (
    <span className="font-mono text-mono text-ink tabular-nums" title={`결제 기한 ${dueAt.replace("T", " ")}`}>
      결제 마감까지 {formatRemaining(due - now)}
    </span>
  );
}

function CancelButton({ applicationId }: { applicationId: number }) {
  const cancel = useCancelApplication();

  const handleClick = () => {
    if (!window.confirm("지원을 취소할까요? 취소한 기수에는 다시 지원할 수 없어요.")) return;
    cancel.mutate(applicationId);
  };

  return (
    <div className="flex flex-col md:items-end gap-xxs">
      <button
        type="button"
        onClick={handleClick}
        disabled={cancel.isPending}
        className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2 disabled:opacity-60 disabled:cursor-not-allowed"
      >
        <span>{cancel.isPending ? "취소 중..." : "지원 취소"}</span>
      </button>
      {cancel.isError && (
        <p role="alert" className="font-caption text-caption text-semantic-error">{errorMessage(cancel.error)}</p>
      )}
    </div>
  );
}
