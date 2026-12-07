import { apiFetch } from "./client";
import type { ApplicationAnswers, ApplicationStatus } from "./applications";
import type { CohortStatus, CourseCategory, CourseDetail } from "./courses";
import type { PaymentStatus, RefundRecord } from "./payments";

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
  /** 얼리버드 가격 (FR-EXT-02). 없으면 null */
  earlyBirdPrice: number | null;
  /** 얼리버드 마감 시각 (서울). 이 시각 전에 결제를 시작하면 얼리버드 가격 */
  earlyBirdEndAt: string | null;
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
  | "earlyBirdPrice"
  | "earlyBirdEndAt"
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

// ---- 결제·환불 현황, 대시보드 (docs/api.md "관리자 결제·환불 현황", "관리자 대시보드") ----

/** 관리자 화면의 결제 한 건 */
export type AdminPayment = {
  paymentId: number;
  applicationId: number;
  cohortId: number;
  orderId: string;
  /** 예: "백엔드 자바 스프링 부트캠프 12기" */
  orderName: string;
  member: { id: number; loginId: string; name: string };
  amount: number;
  method: string | null;
  /** DONE(결제 완료) / PARTIAL_CANCELED(부분 환불) / CANCELED(전액 환불) */
  status: PaymentStatus;
  approvedAt: string | null;
  /** 마지막 환불 기록. status가 DONE인데 refund.status가 FAILED면 환불 처리 중(needsAction이면 처리 필요) */
  refund: RefundRecord | null;
};

export type AdminPayments = {
  summary: { paymentCount: number; paidAmount: number; refundedAmount: number; netAmount: number };
  /** 최근에 결제한 순 */
  payments: AdminPayment[];
};

export type Dashboard = {
  recruitingCohortCount: number;
  pendingReviewCount: number;
  pendingPaymentCount: number;
  /** 이번 주(월요일부터) 환불 요청 수 */
  weeklyRefundCount: number;
  /** 모집 마감이 빠른 순 */
  recruitingCohorts: {
    cohortId: number;
    courseTitle: string;
    generation: number;
    recruitEndAt: string;
    /** 회원이 취소한 지원은 빼고 센다 */
    applicationCount: number;
    pendingReviewCount: number;
    pendingPaymentCount: number;
    confirmedCount: number;
    capacity: number;
  }[];
  /** 최근 결제 5건 */
  recentPayments: AdminPayment[];
};

export function fetchAdminPayments(cohortId?: number) {
  const query = cohortId ? `?cohortId=${cohortId}` : "";
  return apiFetch<AdminPayments>(`/api/admin/payments${query}`);
}

/** 실패한 환불을 다시 시도한다 (FR-RFD-05). 바뀐 결제 한 건을 돌려준다. */
export function retryRefund(refundId: number) {
  return apiFetch<AdminPayment>(`/api/admin/refunds/${refundId}/retry`, { method: "POST" });
}

export function fetchDashboard() {
  return apiFetch<Dashboard>("/api/admin/dashboard");
}

// ---- 쿠폰 (docs/api.md "관리자 쿠폰", FR-EXT-03) ----

export type DiscountType = "FIXED" | "RATE";
export type CouponStatus = "SCHEDULED" | "ACTIVE" | "SOLD_OUT" | "EXPIRED" | "STOPPED";

export type AdminCoupon = {
  id: number;
  /** 회원이 결제 화면에 입력하는 코드 (대문자) */
  code: string;
  name: string;
  discountType: DiscountType;
  /** 정액이면 원, 정률이면 % */
  discountValue: number;
  validFrom: string;
  validUntil: string;
  totalQuantity: number;
  /** 지금 쓰이고 있는 수 (복원된 사용은 빼고) */
  usedCount: number;
  status: CouponStatus;
};

/** 쿠폰 등록 요청 본문 */
export type CouponInput = Pick<
  AdminCoupon,
  "code" | "name" | "discountType" | "discountValue" | "validFrom" | "validUntil" | "totalQuantity"
>;

export function fetchAdminCoupons() {
  return apiFetch<AdminCoupon[]>("/api/admin/coupons");
}

export function createCoupon(input: CouponInput) {
  return apiFetch<AdminCoupon>("/api/admin/coupons", { method: "POST", body: input });
}

/** 사용 중지. 이미 이 쿠폰으로 결제한 건은 그대로다. */
export function deactivateCoupon(couponId: number) {
  return apiFetch<AdminCoupon>(`/api/admin/coupons/${couponId}/deactivate`, { method: "PATCH" });
}
