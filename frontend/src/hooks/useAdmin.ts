import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  changeCohortStatus,
  createCohort,
  createCoupon,
  createCourse,
  deactivateCoupon,
  fetchAdminCohorts,
  fetchAdminCoupons,
  fetchAdminCourse,
  fetchAdminCourses,
  fetchAdminPayments,
  fetchDashboard,
  fetchCohortApplications,
  retryRefund,
  reviewApplication,
  updateCohort,
  updateCourse,
  type CohortInput,
  type CouponInput,
  type CourseInput,
  type ReviewResult,
} from "../api/admin";
import type { ApplicationStatus } from "../api/applications";
import type { CohortStatus } from "../api/courses";

// 관리자 화면의 서버 데이터. 저장(mutation)에 성공하면 관련 목록을 "오래됨"으로 표시해 다시 받아 오게 한다.
// ["admin", ...]은 관리자 화면, ["courses", ...]는 사용자 화면(메인·목록·상세)의 데이터다.

export function useAdminCourses() {
  return useQuery({ queryKey: ["admin", "courses"], queryFn: fetchAdminCourses });
}

export function useAdminCourse(courseId: number | null) {
  return useQuery({
    queryKey: ["admin", "courses", courseId],
    queryFn: () => fetchAdminCourse(courseId!),
    enabled: courseId !== null,
    // 수정 폼은 항상 최신 내용으로 채운다.
    staleTime: 0,
  });
}

export function useAdminCohorts(filter: { courseId?: number; status?: CohortStatus }) {
  return useQuery({ queryKey: ["admin", "cohorts", filter], queryFn: () => fetchAdminCohorts(filter) });
}

/** 과정이나 기수가 바뀌면 관리자 목록과 사용자 화면을 모두 새로 받는다. */
function useInvalidateCourseData() {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: ["admin"] }),
      queryClient.invalidateQueries({ queryKey: ["courses"] }),
    ]);
}

export function useSaveCourse() {
  const invalidate = useInvalidateCourseData();
  return useMutation({
    mutationFn: ({ courseId, input }: { courseId: number | null; input: CourseInput }) =>
      courseId === null ? createCourse(input) : updateCourse(courseId, input),
    onSuccess: invalidate,
  });
}

export function useSaveCohort() {
  const invalidate = useInvalidateCourseData();
  return useMutation({
    mutationFn: ({ cohortId, input }: { cohortId: number | null; input: CohortInput }) =>
      cohortId === null ? createCohort(input) : updateCohort(cohortId, input),
    onSuccess: invalidate,
  });
}

export function useChangeCohortStatus() {
  const invalidate = useInvalidateCourseData();
  return useMutation({
    mutationFn: ({ cohortId, status }: { cohortId: number; status: CohortStatus }) =>
      changeCohortStatus(cohortId, status),
    onSuccess: invalidate,
  });
}

/** 기수별 지원자 목록 (A-04). 심사 화면은 항상 최신 상태로 본다. */
export function useCohortApplications(cohortId: number, status?: ApplicationStatus) {
  return useQuery({
    queryKey: ["admin", "applications", cohortId, status ?? "ALL"],
    queryFn: () => fetchCohortApplications(cohortId, status),
    enabled: Number.isInteger(cohortId) && cohortId > 0,
    staleTime: 0,
  });
}

/** 합격·불합격. 성공하면 그 기수의 목록(모든 상태 탭)과 개수를 다시 받는다. */
export function useReviewApplication(cohortId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ applicationId, result }: { applicationId: number; result: ReviewResult }) =>
      reviewApplication(applicationId, result),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["admin", "applications", cohortId] }),
  });
}

/** 결제·환불 현황 (A-05). cohortId를 빼면 모든 기수 */
export function useAdminPayments(cohortId?: number) {
  return useQuery({
    queryKey: ["admin", "payments", cohortId ?? "ALL"],
    queryFn: () => fetchAdminPayments(cohortId),
    staleTime: 0,
  });
}

/** 실패한 환불 다시 시도. 성공하면 결제·환불 현황과 대시보드를 다시 받는다. */
export function useRetryRefund() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (refundId: number) => retryRefund(refundId),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["admin"] }),
  });
}

/** 대시보드 (A-01) */
export function useDashboard() {
  return useQuery({ queryKey: ["admin", "dashboard"], queryFn: fetchDashboard, staleTime: 0 });
}

/** 쿠폰 목록 (A-06). 사용 수가 결제로 바뀌므로 항상 새로 받는다. */
export function useAdminCoupons() {
  return useQuery({ queryKey: ["admin", "coupons"], queryFn: fetchAdminCoupons, staleTime: 0 });
}

export function useCreateCoupon() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: CouponInput) => createCoupon(input),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["admin", "coupons"] }),
  });
}

export function useDeactivateCoupon() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (couponId: number) => deactivateCoupon(couponId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["admin", "coupons"] }),
  });
}
