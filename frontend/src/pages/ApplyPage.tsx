import { useState, type FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { MAX_ANSWER_LENGTH, type ApplicationChannel, type CohortWithCourse } from "../api/applications";
import { ApiError, errorMessage } from "../api/client";
import { ErrorState, LoadingState } from "../components/QueryState";
import { useCohort, useSubmitApplication } from "../hooks/useApplications";
import { useAuth } from "../hooks/useAuth";
import { CHANNELS, CHANNEL_LABEL } from "../utils/application";
import { CATEGORY_LABEL, COHORT_STATUS_LABEL, formatDate, formatPrice } from "../utils/course";
import { formatPhone } from "../utils/member";
import NotFoundPage from "./NotFoundPage";

// U-05 지원서 작성 (FR-APP-01). 원본 시안: docs/design/stitch/u_05_cohorts_id_apply/code.html
// 로그인한 회원만 들어온다 (routes.tsx의 RequireLogin). 입력값은 서버가 최종으로 검사하고, 틀리면 서버 문구를 보여 준다.

const textareaClass =
  "bg-surface-1 border border-hairline rounded-md p-sm font-body text-body text-ink placeholder:text-ink-muted focus:border-ink focus:ring-0";
const readOnlyClass =
  "bg-surface-2 border border-hairline rounded-md px-sm py-sm min-h-11 font-body text-body text-ink cursor-not-allowed";

export default function ApplyPage() {
  const cohortId = Number(useParams().cohortId);
  const { data, isPending, isError, error, refetch } = useCohort(cohortId);

  if (!Number.isInteger(cohortId) || cohortId <= 0) return <NotFoundPage />;
  if (isError) {
    if (error instanceof ApiError && error.status === 404) return <NotFoundPage />;
    return (
      <main className="flex-1 max-w-3xl w-full mx-auto px-lg py-xxl">
        <ErrorState error={error} onRetry={() => refetch()} />
      </main>
    );
  }
  if (isPending) {
    return (
      <main className="flex-1 max-w-3xl w-full mx-auto px-lg py-xxl">
        <LoadingState label="기수 정보를 불러오는 중이에요." />
      </main>
    );
  }

  return (
    <main className="flex-1 max-w-3xl w-full mx-auto px-lg py-xxl flex flex-col gap-xl">
      <div className="flex flex-col gap-xs">
        <span className="font-eyebrow text-eyebrow text-ink-muted">수강 지원</span>
        <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">지원서 작성</h1>
      </div>

      <CohortSummary data={data} />

      {data.cohort.status === "RECRUITING" ? (
        <ApplyForm cohortId={cohortId} />
      ) : (
        <section className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col items-start gap-md">
          <p className="font-body text-body text-ink">
            지금은 지원할 수 없는 기수예요. ({COHORT_STATUS_LABEL[data.cohort.status]})
          </p>
          <Link to={`/courses/${data.course.id}`} className="font-button text-button text-ink underline underline-offset-4">
            과정 상세로 돌아가기
          </Link>
        </section>
      )}
    </main>
  );
}

/** 1. 기수 요약 */
function CohortSummary({ data: { course, cohort } }: { data: CohortWithCourse }) {
  return (
    <section className="bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col md:flex-row md:items-center justify-between gap-md">
      <div className="flex flex-col gap-xxs">
        <span className="font-caption text-caption text-ink-muted">
          {CATEGORY_LABEL[course.category]} · {cohort.generation}기
        </span>
        <h2 className="font-card text-card-title text-ink">{course.title}</h2>
        <span className="font-body text-body-sm text-ink-muted tabular-nums">
          교육 기간 {formatDate(cohort.startDate)} ~ {formatDate(cohort.endDate)}
        </span>
      </div>
      <div className="flex flex-col md:items-end gap-xxs">
        <span className="font-caption text-caption text-ink-muted">수강료</span>
        <span className="font-headline text-headline text-ink tabular-nums">{formatPrice(cohort.price)}</span>
      </div>
    </section>
  );
}

function ApplyForm({ cohortId }: { cohortId: number }) {
  const { member } = useAuth();
  const navigate = useNavigate();
  const submit = useSubmitApplication();

  const [motivation, setMotivation] = useState("");
  const [experience, setExperience] = useState("");
  const [channel, setChannel] = useState<ApplicationChannel | "">("");

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    submit.mutate(
      { cohortId, input: { motivation, experience, channel: channel || null } },
      { onSuccess: (saved) => navigate(`/applications/${saved.id}/done`, { replace: true }) },
    );
  };

  const duplicated = submit.error instanceof ApiError && submit.error.code === "DUPLICATE_APPLICATION";

  return (
    <form onSubmit={handleSubmit} className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-xl">
      {/* 2. 지원자 정보 (읽기 전용): 바꾸려면 마이페이지 "내 정보"에서 */}
      <section className="flex flex-col gap-md pb-lg border-b border-hairline-soft">
        <div className="flex flex-wrap items-baseline justify-between gap-xs">
          <h2 className="font-card text-card-title text-ink">지원자 정보</h2>
          <Link to="/my#profile" className="font-caption text-caption text-ink-muted underline underline-offset-4 hover:text-ink">
            내 정보 수정
          </Link>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-md">
          <div className="flex flex-col gap-xs">
            <label htmlFor="applicant-name" className="font-body text-body-sm text-ink-muted">이름 (자동 입력)</label>
            <input id="applicant-name" type="text" value={member?.name ?? ""} readOnly className={readOnlyClass} />
          </div>
          <div className="flex flex-col gap-xs">
            <label htmlFor="applicant-phone" className="font-body text-body-sm text-ink-muted">연락처 (자동 입력)</label>
            <input
              id="applicant-phone"
              type="tel"
              value={member ? formatPhone(member.phone) : ""}
              readOnly
              className={`${readOnlyClass} tabular-nums`}
            />
          </div>
        </div>
      </section>

      {/* 3. 지원 문항 */}
      <section className="flex flex-col gap-lg">
        <h2 className="font-card text-card-title text-ink">지원 문항</h2>
        <div className="flex flex-col gap-xs">
          <label htmlFor="motivation" className="font-body text-body-sm text-ink">지원 동기 *</label>
          <textarea
            id="motivation"
            rows={5}
            required
            maxLength={MAX_ANSWER_LENGTH}
            placeholder="부트캠프에 지원하는 이유와 수료 후 목표를 작성해 주세요."
            value={motivation}
            onChange={(e) => setMotivation(e.target.value)}
            className={textareaClass}
          />
          <CharCount value={motivation} />
        </div>
        <div className="flex flex-col gap-xs">
          <label htmlFor="experience" className="font-body text-body-sm text-ink">관련 경험 (선택)</label>
          <textarea
            id="experience"
            rows={4}
            maxLength={MAX_ANSWER_LENGTH}
            placeholder="학습 경험, 프로젝트, GitHub 주소 등이 있다면 자유롭게 작성해 주세요."
            value={experience}
            onChange={(e) => setExperience(e.target.value)}
            className={textareaClass}
          />
          <CharCount value={experience} />
        </div>
        <div className="flex flex-col gap-xs">
          <label htmlFor="channel" className="font-body text-body-sm text-ink">유입 경로</label>
          <select
            id="channel"
            value={channel}
            onChange={(e) => setChannel(e.target.value as ApplicationChannel | "")}
            className="bg-surface-1 border border-hairline rounded-md px-sm py-sm min-h-11 font-body text-body text-ink focus:border-ink focus:ring-0"
          >
            <option value="">선택해 주세요</option>
            {CHANNELS.map((c) => (
              <option key={c} value={c}>
                {CHANNEL_LABEL[c]}
              </option>
            ))}
          </select>
        </div>
      </section>

      {/* 4. 동의 & 5. 제출 */}
      <div className="flex flex-col gap-lg pt-md border-t border-hairline-soft">
        <label className="flex items-start gap-sm cursor-pointer">
          <input type="checkbox" required className="mt-xxs rounded-xs border-hairline text-primary focus:ring-primary" />
          <span className="font-body text-body-sm text-ink">개인정보 수집·이용에 동의합니다 (필수)</span>
        </label>

        {submit.isError && (
          <p role="alert" className="font-body text-body-sm text-semantic-error">
            {errorMessage(submit.error)}
            {duplicated && (
              <>
                {" "}
                <Link to="/my" className="underline underline-offset-4">지원 현황 보기</Link>
              </>
            )}
          </p>
        )}

        <button
          type="submit"
          disabled={submit.isPending}
          className="w-full inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-12 rounded-md hover:opacity-90 disabled:opacity-60 disabled:cursor-not-allowed"
        >
          {submit.isPending ? "제출 중..." : "지원서 제출"}
        </button>
      </div>
    </form>
  );
}

function CharCount({ value }: { value: string }) {
  return (
    <span className="self-end font-caption text-caption text-ink-muted tabular-nums">
      {value.length.toLocaleString("ko-KR")} / {MAX_ANSWER_LENGTH.toLocaleString("ko-KR")}자
    </span>
  );
}
