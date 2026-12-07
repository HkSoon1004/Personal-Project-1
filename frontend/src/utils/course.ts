import type { Cohort, CohortStatus, CourseCategory } from "../api/courses";

// 과정·기수를 화면에 보여 줄 때 쓰는 이름표와 계산 (메인·목록·상세가 함께 쓴다)

/** 분야 탭 순서와 한글 이름 */
export const CATEGORIES: CourseCategory[] = ["BACKEND", "FRONTEND", "DESIGN", "PM"];

export const CATEGORY_LABEL: Record<CourseCategory, string> = {
  BACKEND: "백엔드",
  FRONTEND: "프론트엔드",
  DESIGN: "UI/UX 디자인",
  PM: "PM",
};

export const COHORT_STATUS_LABEL: Record<CohortStatus, string> = {
  SCHEDULED: "모집예정",
  RECRUITING: "모집중",
  CLOSED: "모집 마감",
  IN_PROGRESS: "교육 진행중",
  FINISHED: "교육 종료",
  CANCELED: "폐강",
};

/** 커리어핏의 모든 과정은 국비지원(내일배움카드) 과정이다. 기수마다 국비/자비를 나누지 않는다. */
export const FUNDING_LABEL = "국비지원";

export const isCategory = (value: string | null): value is CourseCategory =>
  CATEGORIES.includes(value as CourseCategory);

export const formatPrice = (won: number) => `${won.toLocaleString("ko-KR")}원`;

/** "2027-01-04" 또는 "2026-12-15T23:59:59" → "2027.01.04" */
export const formatDate = (value: string) => value.slice(0, 10).replace(/-/g, ".");

/** "2026-12-03T10:00:05" → "2026.12.03 10:00" */
export const formatDateTime = (value: string) => `${formatDate(value)} ${value.slice(11, 16)}`;

/** 지금 서울 날짜 "2026-12-02" (사용자 컴퓨터 시간대와 상관없이 서울 기준) */
const todayInSeoul = () => new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Seoul" }).format(new Date());

/** 모집 마감일까지 남은 일수. 마감일 당일은 0, 이미 지났으면 음수 */
export function daysUntilRecruitEnd(cohort: Cohort): number {
  const toUtcDay = (date: string) => Date.parse(`${date.slice(0, 10)}T00:00:00Z`);
  return Math.round((toUtcDay(cohort.recruitEndAt) - toUtcDay(todayInSeoul())) / 86_400_000);
}

/** 배지 문구: "D-15", 당일은 "D-DAY". 마감이 지났으면 null */
export function ddayLabel(cohort: Cohort): string | null {
  const days = daysUntilRecruitEnd(cohort);
  if (days < 0) return null;
  return days === 0 ? "D-DAY" : `D-${days}`;
}

/** 지금 얼리버드 기간이면 얼리버드 가격, 아니면 null. 마감 시각(서울) 정각부터는 정가다 (백엔드와 같은 규칙) */
export function activeEarlyBirdPrice(cohort: Cohort): number | null {
  if (cohort.earlyBirdPrice === null || !cohort.earlyBirdEndAt) return null;
  return Date.now() < Date.parse(`${cohort.earlyBirdEndAt.slice(0, 19)}+09:00`) ? cohort.earlyBirdPrice : null;
}

/** 지금 결제를 시작하면 적용되는 수강료 (쿠폰 할인 전) */
export const currentPrice = (cohort: Cohort) => activeEarlyBirdPrice(cohort) ?? cohort.price;

/** 과정 카드·상세에서 먼저 보여 줄 기수: 모집중 → 모집예정 → 그 외(가장 최근 기수) */
export function representativeCohort(cohorts: Cohort[]): Cohort | undefined {
  return (
    cohorts.find((c) => c.status === "RECRUITING") ??
    cohorts.find((c) => c.status === "SCHEDULED") ??
    cohorts[cohorts.length - 1]
  );
}
