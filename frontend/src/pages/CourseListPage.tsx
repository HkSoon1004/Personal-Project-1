import { Link, useSearchParams } from "react-router";
import type { Cohort, CourseSummary } from "../api/courses";
import { ErrorState, LoadingState } from "../components/QueryState";
import { useCourses } from "../hooks/useCourses";
import {
  CATEGORIES,
  CATEGORY_LABEL,
  COHORT_STATUS_LABEL,
  ddayLabel,
  formatDate,
  formatPrice,
  isCategory,
  representativeCohort,
} from "../utils/course";

// U-02 과정 목록. 원본 시안: docs/design/stitch/u_02_courses/code.html
// GET /api/courses로 공개 과정을 모두 받아 분야 탭으로 거른다. 선택한 분야는 주소(?category=BACKEND)에 남긴다.

const STATUS_DOT: Partial<Record<Cohort["status"], string>> = {
  RECRUITING: "bg-semantic-success",
  SCHEDULED: "bg-accent",
};

function CourseCard({ course }: { course: CourseSummary }) {
  const cohort = representativeCohort(course.cohorts);

  return (
    <Link
      to={`/courses/${course.id}`}
      className="h-full bg-surface-1 text-ink border border-hairline rounded-lg p-lg flex flex-col justify-between gap-lg hover:border-ink transition-colors duration-state-change focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
    >
      <div className="flex flex-col gap-sm">
        <div className="flex items-center justify-between gap-xs">
          <span className="inline-flex items-center gap-xxs">
            <span className="font-caption text-caption bg-surface-2 text-ink px-sm py-xxs rounded-xs">{CATEGORY_LABEL[course.category]}</span>
            {cohort?.fundingType === "GOVERNMENT" && (
              <span className="font-caption text-caption bg-accent text-on-primary px-sm py-xxs rounded-xs">국비</span>
            )}
          </span>
          {cohort && <StatusBadge cohort={cohort} />}
        </div>
        <h2 className="font-card text-card-title text-ink">{course.title}</h2>
        <p className="font-body text-body-sm text-ink-muted">{course.summary}</p>
      </div>
      {cohort ? (
        <CohortSummary cohort={cohort} />
      ) : (
        <p className="pt-md border-t border-hairline-soft font-caption text-caption text-ink-muted">다음 기수를 준비하고 있어요.</p>
      )}
    </Link>
  );
}

function StatusBadge({ cohort }: { cohort: Cohort }) {
  const dday = cohort.status === "RECRUITING" ? ddayLabel(cohort) : null;
  const active = cohort.status === "RECRUITING" || cohort.status === "SCHEDULED";
  return (
    <span className="inline-flex items-center gap-xs">
      <span className={`w-2 h-2 rounded-full ${STATUS_DOT[cohort.status] ?? "bg-ink-tertiary"}`} aria-hidden="true"></span>
      <span className={`font-caption text-caption ${active ? "text-ink" : "text-ink-muted"}`}>{COHORT_STATUS_LABEL[cohort.status]}</span>
      {dday && <span className="font-mono text-mono bg-accent text-on-primary px-xs rounded-xs tabular-nums">{dday}</span>}
    </span>
  );
}

function CohortSummary({ cohort }: { cohort: Cohort }) {
  const closed = cohort.status !== "RECRUITING" && cohort.status !== "SCHEDULED";
  const cohortLabel =
    cohort.status === "RECRUITING"
      ? `다음 기수 (${cohort.generation}기)`
      : cohort.status === "SCHEDULED"
        ? `${cohort.generation}기 · ${formatDate(cohort.recruitStartAt)} 모집 시작`
        : `${cohort.generation}기 (${COHORT_STATUS_LABEL[cohort.status]})`;

  return (
    <div className="flex flex-col gap-xs pt-md border-t border-hairline-soft">
      <div className="flex items-center justify-between gap-sm">
        <span className="font-caption text-caption text-ink-muted">{cohortLabel}</span>
        <span className={`font-body text-body-sm tabular-nums whitespace-nowrap ${closed ? "text-ink-muted" : "text-ink"}`}>
          {formatDate(cohort.startDate)} 개강
        </span>
      </div>
      <div className="flex items-center justify-between">
        <span className="font-caption text-caption text-ink-muted">수강료</span>
        <span className="font-button text-button text-ink tabular-nums">{formatPrice(cohort.price)}</span>
      </div>
    </div>
  );
}

export default function CourseListPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const param = searchParams.get("category");
  const category = isCategory(param) ? param : null; // null이면 전체
  const { data: allCourses, isPending, isError, error, refetch } = useCourses();

  const selectCategory = (next: typeof category) =>
    setSearchParams(next ? { category: next } : {}, { replace: true });

  const tabs = [
    { value: null, label: "전체" },
    ...CATEGORIES.map((c) => ({ value: c, label: CATEGORY_LABEL[c] })),
  ];
  const countOf = (value: typeof category) =>
    allCourses ? allCourses.filter((c) => value === null || c.category === value).length : null;
  const courses = allCourses?.filter((c) => category === null || c.category === category) ?? [];

  return (
    <main className="flex-1 max-w-[1280px] w-full mx-auto px-lg py-xxl">
      <div className="flex flex-col gap-xs mb-xl">
        <span className="font-eyebrow text-eyebrow text-ink-muted">전체 커리큘럼</span>
        <h1 className="font-display text-display-lg-mobile md:text-display-lg text-ink">전체 과정</h1>
      </div>

      {/* 1. 분야 필터 탭 */}
      <div className="mb-xl overflow-x-auto">
        <div role="tablist" aria-label="과정 분야 필터" className="inline-flex items-center gap-xs bg-surface-2 p-xxs rounded-pill">
          {tabs.map((tab) => {
            const selected = category === tab.value;
            const count = countOf(tab.value);
            return (
              <button
                key={tab.label}
                type="button"
                role="tab"
                aria-selected={selected}
                onClick={() => selectCategory(tab.value)}
                className={`inline-flex items-center gap-xs whitespace-nowrap font-button text-button px-md py-xs min-h-10 rounded-pill transition-colors duration-state-change ${
                  selected ? "bg-surface-1 text-ink" : "bg-transparent text-ink-muted hover:text-ink"
                }`}
              >
                <span>{tab.label}</span>
                {count !== null && <span className="font-mono text-mono text-ink-muted">{count}</span>}
              </button>
            );
          })}
        </div>
      </div>

      {/* 2. 과정 카드 */}
      {isPending ? (
        <LoadingState />
      ) : isError ? (
        <ErrorState error={error} onRetry={() => refetch()} />
      ) : courses.length > 0 ? (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-lg items-stretch">
          {courses.map((course) => (
            <CourseCard key={course.id} course={course} />
          ))}
        </div>
      ) : (
        <p className="font-body text-body text-ink-muted py-xxl text-center">이 분야에는 아직 열린 과정이 없어요.</p>
      )}
    </main>
  );
}
