import { useState } from "react";
import { Link, useParams } from "react-router";
import { ApiError } from "../api/client";
import type { Cohort, CourseDetail as Course } from "../api/courses";
import FaqList, { type Faq } from "../components/FaqList";
import { ErrorState, LoadingState } from "../components/QueryState";
import { useCourse } from "../hooks/useCourses";
import {
  CATEGORY_LABEL,
  COHORT_STATUS_LABEL,
  FUNDING_LABEL,
  ddayLabel,
  formatDate,
  formatPrice,
  representativeCohort,
} from "../utils/course";
import NotFoundPage from "./NotFoundPage";

// U-03 과정 상세. 원본 시안: docs/design/stitch/u_03_courses_id/code.html
// 주소의 courseId로 GET /api/courses/{courseId}를 불러 그린다.

const COMMON_FAQS: Faq[] = [
  {
    q: "합격 후 결제는 언제까지 완료해야 하나요?",
    a: "합격 안내 메일 발송 시점으로부터 72시간 이내에 결제를 완료하셔야 수강이 최종 확정됩니다.",
  },
  {
    q: "환불 규정은 어떻게 되나요?",
    a: "개강 전 전액 환불, 총 교육 기간 1/3 경과 전 2/3 환불, 1/2 경과 전 1/2 환불, 이후에는 환불이 불가합니다.",
  },
  {
    q: "국비지원 기수와 자비 기수는 무엇이 다른가요?",
    a: "국비지원 기수는 국민내일배움카드로 교육비를 지원받고 훈련장려금도 받을 수 있습니다. 자비 기수는 카드 없이 수강료를 결제해 수강합니다. 자세한 내용은 내일배움카드 안내 페이지를 확인해 주세요.",
  },
];

const SELECTION_STEPS = ["지원서 제출", "서류 심사", "합격 발표", "결제 · 확정"];

export default function CourseDetailPage() {
  const id = Number(useParams().courseId);
  const { data: course, isPending, isError, error, refetch } = useCourse(id);

  // 숫자가 아닌 주소이거나 서버가 404(없는·비공개 과정)를 주면 404 화면
  const notFound = !Number.isInteger(id) || id <= 0 || (error instanceof ApiError && error.status === 404);
  if (notFound) return <NotFoundPage />;
  if (isPending) return <main className="flex-1"><LoadingState /></main>;
  if (isError) return <main className="flex-1"><ErrorState error={error} onRetry={() => refetch()} /></main>;
  // key: 다른 과정으로 이동하면 기수 선택 상태를 새로 시작한다
  return <CourseDetail key={course.id} course={course} />;
}

function CourseDetail({ course }: { course: Course }) {
  const defaultCohort = representativeCohort(course.cohorts);
  const [cohortId, setCohortId] = useState(defaultCohort?.id);
  const cohort = course.cohorts.find((c) => c.id === cohortId) ?? defaultCohort;
  // 과정에 따로 등록한 FAQ를 먼저, 모든 과정에 공통인 FAQ를 뒤에 보여 준다.
  const faqs: Faq[] = [...course.faq.map((f) => ({ q: f.question, a: f.answer })), ...COMMON_FAQS];

  return (
    <main className="flex-1 max-w-[1280px] w-full mx-auto px-lg py-xxl">
      {/* 1. Course Header */}
      <div className="flex flex-col gap-md pb-xl border-b border-hairline">
        <Link to="/courses" className="self-start inline-flex items-center gap-xxs font-caption text-caption text-ink-muted hover:text-ink">
          <span className="material-symbols-outlined text-body-sm" aria-hidden="true">arrow_back</span>
          전체 과정
        </Link>
        <div className="flex flex-wrap items-center gap-xs">
          <span className="font-caption text-caption bg-surface-2 text-ink px-sm py-xxs rounded-xs">{CATEGORY_LABEL[course.category]}</span>
          <span className="font-caption text-caption bg-surface-1 border border-hairline text-ink px-sm py-xxs rounded-xs">6개월 과정 · 온라인 실시간</span>
          {cohort && (
            <span
              className={`font-caption text-caption px-sm py-xxs rounded-xs ${
                cohort.fundingType === "GOVERNMENT" ? "bg-accent text-on-primary" : "bg-surface-1 border border-hairline text-ink"
              }`}
            >
              {cohort.generation}기 {cohort.fundingType === "GOVERNMENT" ? "국비지원" : "자비 수강"}
            </span>
          )}
        </div>
        <h1 className="font-display text-display-lg-mobile md:text-display-lg text-ink">{course.title}</h1>
        <p className="font-body text-body-lg text-ink-muted max-w-2xl">{course.lead}</p>
      </div>

      {/* Main 2-column layout: Left content + Right Sticky Cohort Selector */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-xxl pt-xl items-start">
        <div className="lg:col-span-8 flex flex-col gap-xxl min-w-0">
          {/* 2. Section Anchor Tabs */}
          <nav aria-label="과정 상세 섹션" className="flex flex-wrap items-center gap-xs bg-surface-2 p-xxs rounded-pill w-fit">
            <a href="#intro" className="bg-surface-1 text-ink font-button text-button px-md py-xs rounded-pill">소개</a>
            <a href="#curriculum" className="text-ink-muted font-button text-button px-md py-xs rounded-pill hover:text-ink">커리큘럼</a>
            <a href="#eligibility" className="text-ink-muted font-button text-button px-md py-xs rounded-pill hover:text-ink">지원 대상</a>
            <a href="#faq" className="text-ink-muted font-button text-button px-md py-xs rounded-pill hover:text-ink">FAQ</a>
          </nav>

          {/* 3. 과정 소개 */}
          <section id="intro" className="flex flex-col gap-lg scroll-mt-32">
            <h2 className="font-headline text-headline text-ink">과정 소개</h2>
            <div className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg">
              <div className="grid grid-cols-1 md:grid-cols-3 gap-md">
                {course.highlights.map((h) => (
                  <div key={h.label} className="bg-canvas rounded-lg p-md flex flex-col gap-xxs">
                    <span className="font-caption text-caption text-ink-muted">{h.label}</span>
                    <span className="font-card text-card-title text-ink tabular-nums">{h.value}</span>
                  </div>
                ))}
              </div>
              <p className="font-body text-body text-ink-muted">{course.description}</p>
              <div className="flex flex-col gap-xs pt-md border-t border-hairline-soft">
                <span className="font-caption text-caption text-ink-muted">배우는 기술·도구</span>
                <ul className="flex flex-wrap gap-xs">
                  {course.tools.map((tool) => (
                    <li key={tool} className="font-mono text-mono bg-canvas border border-hairline-soft text-ink px-sm py-xxs rounded-xs">
                      {tool}
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          </section>

          {/* 4. 커리큘럼 (개월차별 아코디언) */}
          <section id="curriculum" className="flex flex-col gap-lg scroll-mt-32">
            <h2 className="font-headline text-headline text-ink">커리큘럼</h2>
            <div className="flex flex-col gap-sm">
              {course.curriculum.map((step, i) => (
                <details key={step.period} open={i === 0} className="group bg-surface-1 border border-hairline rounded-lg p-lg">
                  <summary className="flex items-center justify-between gap-md cursor-pointer list-none [&::-webkit-details-marker]:hidden">
                    <span className="font-card text-card-title text-ink">
                      {step.period} · {step.title}
                    </span>
                    <span className="material-symbols-outlined text-ink-muted shrink-0 transition-transform duration-state-change group-open:rotate-180" aria-hidden="true">
                      expand_more
                    </span>
                  </summary>
                  <p className="font-body text-body-sm text-ink-muted mt-md pt-md border-t border-hairline-soft">{step.description}</p>
                </details>
              ))}
            </div>
          </section>

          {/* 5. 지원 대상 · 선발 절차 */}
          <section id="eligibility" className="flex flex-col gap-lg scroll-mt-32">
            <h2 className="font-headline text-headline text-ink">지원 대상 및 선발 절차</h2>
            <div className="bg-surface-1 border border-hairline rounded-lg p-xl flex flex-col gap-lg">
              <p className="font-body text-body text-ink">{course.targetAudience}</p>
              <ol className="grid grid-cols-2 md:grid-cols-4 gap-md pt-md border-t border-hairline-soft">
                {SELECTION_STEPS.map((step, i) => (
                  <li key={step} className="flex flex-col gap-xxs">
                    <span className="font-mono text-mono text-ink-muted">STEP {i + 1}</span>
                    <span className="font-button text-button text-ink">{step}</span>
                  </li>
                ))}
              </ol>
            </div>
          </section>

          {/* 6. FAQ */}
          <section id="faq" className="flex flex-col gap-lg scroll-mt-32">
            <h2 className="font-headline text-headline text-ink">자주 묻는 질문</h2>
            <FaqList items={faqs} />
          </section>
        </div>

        {/* 7. 우측 고정 기수 선택 박스 */}
        <aside className="lg:col-span-4 lg:sticky lg:top-32 bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-lg">
          {cohort ? (
            <CohortPanel cohorts={course.cohorts} cohort={cohort} onSelect={setCohortId} />
          ) : (
            <>
              <span className="font-eyebrow text-eyebrow text-ink-muted">기수 선택</span>
              <p className="font-body text-body-sm text-ink-muted">다음 기수를 준비하고 있어요. 일정이 정해지면 이곳에 안내할게요.</p>
            </>
          )}
        </aside>
      </div>
    </main>
  );
}

/** 오른쪽 기수 선택 박스. 지원 버튼은 모집중(RECRUITING)인 기수에서만 활성화된다 (FR-CRS-04). */
function CohortPanel({ cohorts, cohort, onSelect }: { cohorts: Cohort[]; cohort: Cohort; onSelect: (id: number) => void }) {
  const recruiting = cohort.status === "RECRUITING";
  const dday = recruiting ? ddayLabel(cohort) : null;

  return (
    <>
      <div className="flex items-center justify-between">
        <span className="font-eyebrow text-eyebrow text-ink-muted">기수 선택</span>
        <span className="inline-flex items-center gap-xs">
          <span
            className={`w-2 h-2 rounded-full ${recruiting ? "bg-semantic-success" : "bg-ink-tertiary"}`}
            aria-hidden="true"
          ></span>
          <span className="font-caption text-caption text-ink">{COHORT_STATUS_LABEL[cohort.status]}</span>
          {dday && <span className="font-mono text-mono bg-accent text-on-primary px-xs rounded-xs">{dday}</span>}
        </span>
      </div>

      <div className="flex flex-col gap-xs">
        <label htmlFor="cohort-select" className="font-caption text-caption text-ink-muted">모집 기수</label>
        <select
          id="cohort-select"
          value={cohort.id}
          onChange={(e) => onSelect(Number(e.target.value))}
          className="bg-canvas border border-hairline rounded-md px-sm py-sm font-body text-body-sm text-ink focus:border-ink focus:ring-0"
        >
          {cohorts.map((c) => (
            <option key={c.id} value={c.id}>
              {c.generation}기 ({COHORT_STATUS_LABEL[c.status]} · {formatDate(c.startDate)} 개강)
            </option>
          ))}
        </select>
      </div>

      <div className="flex flex-col gap-sm py-md border-t border-b border-hairline-soft">
        <div className="flex items-center justify-between">
          <span className="font-body text-body-sm text-ink-muted">모집 기간</span>
          <span className="font-body text-body-sm text-ink tabular-nums">
            {formatDate(cohort.recruitStartAt)} ~ {formatDate(cohort.recruitEndAt)}
          </span>
        </div>
        <div className="flex items-center justify-between">
          <span className="font-body text-body-sm text-ink-muted">교육 기간</span>
          <span className="font-body text-body-sm text-ink tabular-nums">
            {formatDate(cohort.startDate)} ~ {formatDate(cohort.endDate)}
          </span>
        </div>
        <div className="flex items-center justify-between">
          <span className="font-body text-body-sm text-ink-muted">남은 자리</span>
          <span className="font-body text-body-sm text-ink tabular-nums">
            {cohort.remainingSeats} / {cohort.capacity}명
          </span>
        </div>
        <div className="flex items-center justify-between">
          <span className="font-body text-body-sm text-ink-muted">수강 방식</span>
          <span className="font-body text-body-sm text-ink">{FUNDING_LABEL[cohort.fundingType]}</span>
        </div>
      </div>

      <div className="flex items-baseline justify-between">
        <span className="font-body text-body-sm text-ink-muted">수강료</span>
        <span className="font-headline text-headline text-ink tabular-nums">{formatPrice(cohort.price)}</span>
      </div>

      {recruiting ? (
        <Link
          to={`/cohorts/${cohort.id}/apply`}
          className="w-full inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90"
        >
          <span>{cohort.generation}기 지원하기</span>
        </Link>
      ) : (
        <button
          type="button"
          disabled
          className="w-full inline-flex items-center justify-center bg-surface-2 text-ink-muted font-button text-button px-md py-sm min-h-10 rounded-md cursor-not-allowed"
        >
          {cohort.status === "SCHEDULED" ? `${formatDate(cohort.recruitStartAt)} 모집 시작` : "모집이 마감되었습니다"}
        </button>
      )}
      {cohort.fundingType === "GOVERNMENT" && (
        <Link to="/naeil-card" className="inline-flex items-center justify-center gap-xxs font-caption text-caption text-ink-muted hover:text-ink">
          국비지원 기수는 내일배움카드가 필요해요
          <span className="material-symbols-outlined text-body-sm" aria-hidden="true">arrow_forward</span>
        </Link>
      )}
    </>
  );
}
