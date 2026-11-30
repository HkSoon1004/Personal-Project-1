import { useState } from "react";
import { Link, useParams } from "react-router";
import FaqList, { type Faq } from "../components/FaqList";
import { COHORT_STATUS_LABEL, findCourse, formatPrice, type Course } from "../data/courses";
import NotFoundPage from "./NotFoundPage";

// U-03 과정 상세. 원본 시안: docs/design/stitch/u_03_courses_id/code.html
// 주소의 courseId로 src/data/courses.ts에서 과정을 찾아 그린다. (API 연동 시 GET /api/courses/{id})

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
  const { courseId } = useParams();
  const course = findCourse(courseId);
  if (!course) return <NotFoundPage />;
  // key: 다른 과정으로 이동하면 기수 선택 상태를 새로 시작한다
  return <CourseDetail key={course.slug} course={course} />;
}

function CourseDetail({ course }: { course: Course }) {
  const defaultCohort = course.cohorts.find((c) => c.status === "RECRUITING") ?? course.cohorts[0];
  const [cohortId, setCohortId] = useState(defaultCohort.id);
  const cohort = course.cohorts.find((c) => c.id === cohortId) ?? defaultCohort;
  const recruiting = cohort.status === "RECRUITING";

  return (
    <main className="flex-1 max-w-[1280px] w-full mx-auto px-lg py-xxl">
      {/* 1. Course Header */}
      <div className="flex flex-col gap-md pb-xl border-b border-hairline">
        <Link to="/courses" className="self-start inline-flex items-center gap-xxs font-caption text-caption text-ink-muted hover:text-ink">
          <span className="material-symbols-outlined text-body-sm" aria-hidden="true">arrow_back</span>
          전체 과정
        </Link>
        <div className="flex flex-wrap items-center gap-xs">
          <span className="font-caption text-caption bg-surface-2 text-ink px-sm py-xxs rounded-xs">{course.category}</span>
          <span className="font-caption text-caption bg-surface-1 border border-hairline text-ink px-sm py-xxs rounded-xs">6개월 과정 · 온라인 실시간</span>
          <span
            className={`font-caption text-caption px-sm py-xxs rounded-xs ${
              cohort.funding === "국비지원" ? "bg-accent text-on-primary" : "bg-surface-1 border border-hairline text-ink"
            }`}
          >
            {cohort.no}기 {cohort.funding === "국비지원" ? "국비지원" : "자비 수강"}
          </span>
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
              <p className="font-body text-body text-ink-muted">{course.introBody}</p>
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
                  <p className="font-body text-body-sm text-ink-muted mt-md pt-md border-t border-hairline-soft">{step.desc}</p>
                </details>
              ))}
            </div>
          </section>

          {/* 5. 지원 대상 · 선발 절차 */}
          <section id="eligibility" className="flex flex-col gap-lg scroll-mt-32">
            <h2 className="font-headline text-headline text-ink">지원 대상 및 선발 절차</h2>
            <div className="bg-surface-1 border border-hairline rounded-lg p-xl flex flex-col gap-lg">
              <p className="font-body text-body text-ink">{course.target}</p>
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
            <FaqList items={COMMON_FAQS} />
          </section>
        </div>

        {/* 7. 우측 고정 기수 선택 박스 */}
        <aside className="lg:col-span-4 lg:sticky lg:top-32 bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-lg">
          <div className="flex items-center justify-between">
            <span className="font-eyebrow text-eyebrow text-ink-muted">기수 선택</span>
            <span className="inline-flex items-center gap-xs">
              <span
                className={`w-2 h-2 rounded-full ${recruiting ? "bg-semantic-success" : "bg-ink-tertiary"}`}
                aria-hidden="true"
              ></span>
              <span className="font-caption text-caption text-ink">{COHORT_STATUS_LABEL[cohort.status]}</span>
              {recruiting && cohort.dday !== undefined && (
                <span className="font-mono text-mono bg-accent text-on-primary px-xs rounded-xs">D-{cohort.dday}</span>
              )}
            </span>
          </div>

          <div className="flex flex-col gap-xs">
            <label htmlFor="cohort-select" className="font-caption text-caption text-ink-muted">모집 기수</label>
            <select
              id="cohort-select"
              value={cohortId}
              onChange={(e) => setCohortId(Number(e.target.value))}
              className="bg-canvas border border-hairline rounded-md px-sm py-sm font-body text-body-sm text-ink focus:border-ink focus:ring-0"
            >
              {course.cohorts.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.no}기 ({COHORT_STATUS_LABEL[c.status]} · {c.startDate} 개강)
                </option>
              ))}
            </select>
          </div>

          <div className="flex flex-col gap-sm py-md border-t border-b border-hairline-soft">
            <div className="flex items-center justify-between">
              <span className="font-body text-body-sm text-ink-muted">모집 기간</span>
              <span className="font-body text-body-sm text-ink tabular-nums">
                {cohort.recruitStart} ~ {cohort.recruitEnd}
              </span>
            </div>
            <div className="flex items-center justify-between">
              <span className="font-body text-body-sm text-ink-muted">교육 기간</span>
              <span className="font-body text-body-sm text-ink tabular-nums">
                {cohort.startDate} ~ {cohort.endDate}
              </span>
            </div>
            <div className="flex items-center justify-between">
              <span className="font-body text-body-sm text-ink-muted">남은 자리</span>
              <span className="font-body text-body-sm text-ink tabular-nums">
                {cohort.left} / {cohort.capacity}명
              </span>
            </div>
            <div className="flex items-center justify-between">
              <span className="font-body text-body-sm text-ink-muted">수강 방식</span>
              <span className="font-body text-body-sm text-ink">{cohort.funding}</span>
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
              <span>{cohort.no}기 지원하기</span>
            </Link>
          ) : (
            <button
              type="button"
              disabled
              className="w-full inline-flex items-center justify-center bg-surface-2 text-ink-muted font-button text-button px-md py-sm min-h-10 rounded-md cursor-not-allowed"
            >
              {cohort.status === "UPCOMING" ? `${cohort.recruitStart} 모집 시작` : "모집이 마감되었습니다"}
            </button>
          )}
          {cohort.funding === "국비지원" && (
            <Link to="/naeil-card" className="inline-flex items-center justify-center gap-xxs font-caption text-caption text-ink-muted hover:text-ink">
              국비지원 기수는 내일배움카드가 필요해요
              <span className="material-symbols-outlined text-body-sm" aria-hidden="true">arrow_forward</span>
            </Link>
          )}
        </aside>
      </div>
    </main>
  );
}
