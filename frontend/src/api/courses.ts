import { apiFetch } from "./client";

// 과정·기수 API (docs/api.md "과정·기수")
// 날짜·시각은 Asia/Seoul 기준 문자열이다. 모집 시각 "2026-12-15T23:59:59", 교육 기간 "2027-01-04"

export type CourseCategory = "BACKEND" | "FRONTEND" | "DESIGN" | "PM";

export type CohortStatus = "SCHEDULED" | "RECRUITING" | "CLOSED" | "IN_PROGRESS" | "FINISHED" | "CANCELED";

export type Cohort = {
  id: number;
  /** 기수 번호 (12기 → 12) */
  generation: number;
  status: CohortStatus;
  recruitStartAt: string;
  recruitEndAt: string;
  startDate: string;
  endDate: string;
  capacity: number;
  remainingSeats: number;
  /** 정가 (원 단위 정수) */
  price: number;
  /** 얼리버드 가격 (FR-EXT-02). 없으면 null. 마감 시각이 지났으면 정가가 적용된다 */
  earlyBirdPrice: number | null;
  /** 얼리버드 마감 시각 (서울) */
  earlyBirdEndAt: string | null;
};

export type CourseSummary = {
  id: number;
  title: string;
  category: CourseCategory;
  summary: string;
  /** 기수 번호 순 */
  cohorts: Cohort[];
};

export type CourseDetail = CourseSummary & {
  lead: string;
  description: string;
  highlights: { label: string; value: string }[];
  tools: string[];
  curriculum: { period: string; title: string; description: string }[];
  targetAudience: string;
  faq: { question: string; answer: string }[];
};

/** 공개된 과정 전체. 분야 탭의 개수를 세야 해서 거르지 않고 한 번에 받는다. */
export function fetchCourses() {
  return apiFetch<CourseSummary[]>("/api/courses");
}

export function fetchCourse(courseId: number) {
  return apiFetch<CourseDetail>(`/api/courses/${courseId}`);
}
