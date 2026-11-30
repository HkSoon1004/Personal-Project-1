import { useState } from "react";
import { Link } from "react-router";
import {
  CATEGORIES,
  COHORT_STATUS_LABEL,
  COURSES,
  formatPrice,
  representativeCohort,
  type Cohort,
  type Course,
} from "../data/courses";

// U-02 과정 목록. 원본 시안: docs/design/stitch/u_02_courses/code.html
// 과정 데이터는 src/data/courses.ts를 메인·과정 상세와 함께 쓴다. (API 연동 시 GET /api/courses)

const ALL = "전체";

const STATUS_DOT: Record<Cohort["status"], string> = {
  RECRUITING: "bg-semantic-success",
  UPCOMING: "bg-accent",
  CLOSED: "bg-ink-tertiary",
};

function CourseCard({ course }: { course: Course }) {
  const cohort = representativeCohort(course);
  const closed = cohort.status === "CLOSED";
  const cohortLabel =
    cohort.status === "RECRUITING"
      ? `다음 기수 (${cohort.no}기)`
      : cohort.status === "UPCOMING"
        ? `${cohort.no}기 · ${cohort.recruitStart} 모집 시작`
        : `${cohort.no}기 (모집 마감)`;

  return (
    <Link
      to={`/courses/${course.slug}`}
      className="h-full bg-surface-1 text-ink border border-hairline rounded-lg p-lg flex flex-col justify-between gap-lg hover:border-ink transition-colors duration-state-change focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
    >
      <div className="flex flex-col gap-sm">
        <div className="flex items-center justify-between gap-xs">
          <span className="inline-flex items-center gap-xxs">
            <span className="font-caption text-caption bg-surface-2 text-ink px-sm py-xxs rounded-xs">{course.category}</span>
            {cohort.funding === "국비지원" && (
              <span className="font-caption text-caption bg-accent text-on-primary px-sm py-xxs rounded-xs">국비</span>
            )}
          </span>
          <span className="inline-flex items-center gap-xs">
            <span className={`w-2 h-2 rounded-full ${STATUS_DOT[cohort.status]}`} aria-hidden="true"></span>
            <span className={`font-caption text-caption ${closed ? "text-ink-muted" : "text-ink"}`}>
              {COHORT_STATUS_LABEL[cohort.status]}
            </span>
            {cohort.status === "RECRUITING" && cohort.dday !== undefined && (
              <span className="font-mono text-mono bg-accent text-on-primary px-xs rounded-xs tabular-nums">D-{cohort.dday}</span>
            )}
          </span>
        </div>
        <h2 className="font-card text-card-title text-ink">{course.title}</h2>
        <p className="font-body text-body-sm text-ink-muted">{course.summary}</p>
      </div>
      <div className="flex flex-col gap-xs pt-md border-t border-hairline-soft">
        <div className="flex items-center justify-between gap-sm">
          <span className="font-caption text-caption text-ink-muted">{cohortLabel}</span>
          <span className={`font-body text-body-sm tabular-nums whitespace-nowrap ${closed ? "text-ink-muted" : "text-ink"}`}>
            {cohort.startDate} 개강
          </span>
        </div>
        <div className="flex items-center justify-between">
          <span className="font-caption text-caption text-ink-muted">수강료</span>
          <span className="font-button text-button text-ink tabular-nums">{formatPrice(cohort.price)}</span>
        </div>
      </div>
    </Link>
  );
}

export default function CourseListPage() {
  const [category, setCategory] = useState(ALL);
  const courses = category === ALL ? COURSES : COURSES.filter((c) => c.category === category);
  const countOf = (cat: string) => (cat === ALL ? COURSES.length : COURSES.filter((c) => c.category === cat).length);

  return (
    <main className="flex-1 max-w-[1280px] w-full mx-auto px-lg py-xxl">
      <div className="flex flex-col gap-xs mb-xl">
        <span className="font-eyebrow text-eyebrow text-ink-muted">전체 커리큘럼</span>
        <h1 className="font-display text-display-lg-mobile md:text-display-lg text-ink">전체 과정</h1>
      </div>

      {/* 1. 분야 필터 탭 */}
      <div className="mb-xl overflow-x-auto">
        <div role="tablist" aria-label="과정 분야 필터" className="inline-flex items-center gap-xs bg-surface-2 p-xxs rounded-pill">
          {[ALL, ...CATEGORIES].map((cat) => {
            const selected = category === cat;
            return (
              <button
                key={cat}
                type="button"
                role="tab"
                aria-selected={selected}
                onClick={() => setCategory(cat)}
                className={`inline-flex items-center gap-xs whitespace-nowrap font-button text-button px-md py-xs min-h-10 rounded-pill transition-colors duration-state-change ${
                  selected ? "bg-surface-1 text-ink" : "bg-transparent text-ink-muted hover:text-ink"
                }`}
              >
                <span>{cat}</span>
                <span className="font-mono text-mono text-ink-muted">{countOf(cat)}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* 2. 과정 카드 */}
      {courses.length > 0 ? (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-lg items-stretch">
          {courses.map((course) => (
            <CourseCard key={course.slug} course={course} />
          ))}
        </div>
      ) : (
        <p className="font-body text-body text-ink-muted py-xxl text-center">이 분야에는 아직 열린 과정이 없어요.</p>
      )}
    </main>
  );
}
