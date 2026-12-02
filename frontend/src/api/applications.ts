import { apiFetch } from "./client";
import type { Cohort, CourseCategory } from "./courses";

// 지원서 API (docs/api.md "지원서")

/** 지원서 상태 (REQUIREMENTS.md 5장 상태 머신) */
export type ApplicationStatus =
  | "SUBMITTED"
  | "ACCEPTED"
  | "CONFIRMED"
  | "COMPLETED"
  | "CANCELED"
  | "REJECTED"
  | "EXPIRED"
  | "REFUNDED";

/** 유입 경로 */
export type ApplicationChannel = "SEARCH" | "SNS" | "REFERRAL";

export type ApplicationAnswers = {
  motivation: string;
  experience: string | null;
  channel: ApplicationChannel | null;
};

export type CourseRef = { id: number; title: string; category: CourseCategory };

export type Application = {
  id: number;
  status: ApplicationStatus;
  /** 지원 시각 "2026-12-02T14:05:11" (서울 기준) */
  appliedAt: string;
  /** 합격·불합격 처리 시각. 심사 전에는 null */
  reviewedAt: string | null;
  /** 결제 기한. 합격(ACCEPTED) 전에는 null */
  paymentDueAt: string | null;
  answers: ApplicationAnswers;
  course: CourseRef;
  cohort: Cohort;
};

export type ApplicationInput = {
  motivation: string;
  experience: string;
  /** 고르지 않았으면 null */
  channel: ApplicationChannel | null;
};

/** 기수 하나와 그 과정 (지원서 작성 화면 위쪽 요약) */
export type CohortWithCourse = { course: CourseRef; cohort: Cohort };

/** 지원 문항 하나의 최대 글자 수 (서버와 같은 값) */
export const MAX_ANSWER_LENGTH = 2000;

export function fetchCohort(cohortId: number) {
  return apiFetch<CohortWithCourse>(`/api/cohorts/${cohortId}`);
}

export function submitApplication(cohortId: number, input: ApplicationInput) {
  return apiFetch<Application>(`/api/cohorts/${cohortId}/applications`, { method: "POST", body: input });
}

export function fetchMyApplications() {
  return apiFetch<Application[]>("/api/me/applications");
}

export function fetchApplication(applicationId: number) {
  return apiFetch<Application>(`/api/applications/${applicationId}`);
}

/** 지원 취소. 지원서를 지우지 않고 CANCELED로 바꾼 지원서를 돌려준다. */
export function cancelApplication(applicationId: number) {
  return apiFetch<Application>(`/api/applications/${applicationId}`, { method: "DELETE" });
}
