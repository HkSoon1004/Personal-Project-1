import { apiFetch } from "./client";
import type { ApplicationAnswers, ApplicationStatus } from "./applications";
import type { CohortStatus, CourseCategory, CourseDetail } from "./courses";

// 관리자 과정·기수 API (docs/api.md "관리자 과정·기수"). 관리자가 아니면 백엔드가 401/403으로 막는다.

export type AdminCourseSummary = {
  id: number;
  title: string;
  category: CourseCategory;
  isPublic: boolean;
  cohortCount: number;
};

/** 수정 폼을 채울 과정 상세: 사용자용 상세에서 기수 목록을 빼고 공개 여부를 더한 것 */
export type AdminCourse = Omit<CourseDetail, "cohorts"> & { isPublic: boolean };

/** 과정 등록·수정 요청 본문 */
export type CourseInput = Omit<AdminCourse, "id">;

export type AdminCohort = {
  id: number;
  courseId: number;
  courseTitle: string;
  generation: number;
  status: CohortStatus;
  /** 상태 변경 버튼에 쓸 다음 상태. 더 바꿀 수 없으면 null */
  nextStatus: CohortStatus | null;
  recruitStartAt: string;
  recruitEndAt: string;
  startDate: string;
  endDate: string;
  capacity: number;
  minCapacity: number;
  /** 선점 중 + 결제 완료된 자리 수 */
  reservedCount: number;
  remainingSeats: number;
  price: number;
};

/** 기수 등록·수정 요청 본문 */
export type CohortInput = Pick<
  AdminCohort,
  | "courseId"
  | "generation"
  | "recruitStartAt"
  | "recruitEndAt"
  | "startDate"
  | "endDate"
  | "capacity"
  | "minCapacity"
  | "price"
>;

export function fetchAdminCourses() {
  return apiFetch<AdminCourseSummary[]>("/api/admin/courses");
}

export function fetchAdminCourse(courseId: number) {
  return apiFetch<AdminCourse>(`/api/admin/courses/${courseId}`);
}

export function createCourse(input: CourseInput) {
  return apiFetch<AdminCourse>("/api/admin/courses", { method: "POST", body: input });
}

export function updateCourse(courseId: number, input: CourseInput) {
  return apiFetch<AdminCourse>(`/api/admin/courses/${courseId}`, { method: "PUT", body: input });
}

export function fetchAdminCohorts(filter: { courseId?: number; status?: CohortStatus }) {
  const params = new URLSearchParams();
  if (filter.courseId) params.set("courseId", String(filter.courseId));
  if (filter.status) params.set("status", filter.status);
  const query = params.toString();
  return apiFetch<AdminCohort[]>(`/api/admin/cohorts${query ? `?${query}` : ""}`);
}

export function createCohort(input: CohortInput) {
  return apiFetch<AdminCohort>("/api/admin/cohorts", { method: "POST", body: input });
}

export function updateCohort(cohortId: number, input: CohortInput) {
  return apiFetch<AdminCohort>(`/api/admin/cohorts/${cohortId}`, { method: "PUT", body: input });
}

export function changeCohortStatus(cohortId: number, status: CohortStatus) {
  return apiFetch<AdminCohort>(`/api/admin/cohorts/${cohortId}/status`, { method: "PATCH", body: { status } });
}

// ---- 지원자 심사 (docs/api.md "관리자 지원자 심사") ----

/** 관리자 화면의 지원서 한 건. 회원용 응답과 달리 지원자 연락처가 들어 있다. */
export type AdminApplication = {
  id: number;
  status: ApplicationStatus;
  appliedAt: string;
  reviewedAt: string | null;
  paymentDueAt: string | null;
  answers: ApplicationAnswers;
  applicant: { id: number; name: string; email: string; phone: string };
};

export type CohortApplications = {
  cohort: AdminCohort;
  /** 상태별 지원서 수 (상태 필터와 상관없이 기수 전체 기준) */
  counts: Record<ApplicationStatus, number>;
  /** 최근에 지원한 순 */
  applications: AdminApplication[];
};

export type ReviewResult = "ACCEPTED" | "REJECTED";

export function fetchCohortApplications(cohortId: number, status?: ApplicationStatus) {
  const query = status ? `?status=${status}` : "";
  return apiFetch<CohortApplications>(`/api/admin/cohorts/${cohortId}/applications${query}`);
}

export function reviewApplication(applicationId: number, result: ReviewResult) {
  return apiFetch<AdminApplication>(`/api/admin/applications/${applicationId}/review`, {
    method: "PATCH",
    body: { result },
  });
}
