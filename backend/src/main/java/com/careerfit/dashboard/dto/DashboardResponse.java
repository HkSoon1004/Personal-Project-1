package com.careerfit.dashboard.dto;

import com.careerfit.refund.dto.AdminPaymentResponse;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자 대시보드 (GET /api/admin/dashboard, A-01, FR-ADM-04).
 *
 * @param recruitingCohortCount 모집 중(RECRUITING) 기수 수
 * @param pendingReviewCount    심사 대기(SUBMITTED) 지원서 수. 모든 기수 합
 * @param pendingPaymentCount   결제 대기(ACCEPTED) 지원서 수. 모든 기수 합
 * @param weeklyRefundCount     이번 주(월요일 0시부터, 서울 기준) 환불 요청 수
 * @param recruitingCohorts     모집 중 기수별 현황. 모집 마감이 빠른 순
 * @param recentPayments        최근 결제 5건
 */
public record DashboardResponse(
        int recruitingCohortCount,
        long pendingReviewCount,
        long pendingPaymentCount,
        long weeklyRefundCount,
        List<RecruitingCohort> recruitingCohorts,
        List<AdminPaymentResponse> recentPayments
) {

    /**
     * 모집 중 기수 한 줄.
     *
     * @param applicationCount    지원 수 (회원이 취소한 지원은 빼고)
     * @param pendingReviewCount  심사 대기
     * @param pendingPaymentCount 합격 · 결제 대기
     * @param confirmedCount      수강 확정
     */
    public record RecruitingCohort(
            long cohortId,
            String courseTitle,
            int generation,
            LocalDateTime recruitEndAt,
            long applicationCount,
            long pendingReviewCount,
            long pendingPaymentCount,
            long confirmedCount,
            int capacity
    ) {
    }
}
