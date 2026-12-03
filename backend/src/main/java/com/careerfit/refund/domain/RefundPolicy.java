package com.careerfit.refund.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * 환불액 계산 (REQUIREMENTS.md 6장, CLAUDE.md 도메인 규칙 6). 학원법 시행령의 교습비 반환 기준을 참고한 예시다.
 *
 * <pre>
 * 폐강                              → 결제액 전액
 * 개강 전 (요청일 &lt; 개강일)          → 결제액 전액
 * 개강 후 총 교육 기간의 1/3 경과 전   → 결제액의 2/3
 * 1/3 경과 후 1/2 경과 전            → 결제액의 1/2
 * 1/2 경과 후 (종강 후 포함)          → 환불 없음
 * </pre>
 *
 * 날짜 세는 법 (2026-12-03 결정)
 * <ul>
 *   <li>총 교육 기간 = 개강일부터 종강일까지의 날수. 두 날 모두 센다 (1/4 ~ 1/15 → 12일)</li>
 *   <li>경과 일수 = 개강일부터 요청일까지의 날수. 개강일 당일에 요청하면 1일이 지난 것으로 본다</li>
 *   <li>"1/3 경과 전" = 경과 일수가 총 기간의 1/3보다 작다 (12일 과정이면 3일째까지). 소수 오차가 없게 곱셈으로 비교한다</li>
 *   <li>환불액의 원 단위 아래는 버린다 (1,000,000원의 2/3 → 666,666원)</li>
 * </ul>
 */
public class RefundPolicy {

    /**
     * @param paidAmount     결제한 금액 (원)
     * @param startDate      개강일
     * @param endDate        종강일
     * @param cohortCanceled 기수가 폐강됐는지
     * @param requestDate    환불을 요청한 날 (Asia/Seoul)
     */
    public RefundQuote calculate(long paidAmount, LocalDate startDate, LocalDate endDate, boolean cohortCanceled,
                                 LocalDate requestDate) {
        if (cohortCanceled) {
            return new RefundQuote(paidAmount, RefundRule.COHORT_CANCELED);
        }
        if (requestDate.isBefore(startDate)) {
            return new RefundQuote(paidAmount, RefundRule.BEFORE_START);
        }

        long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        long elapsedDays = ChronoUnit.DAYS.between(startDate, requestDate) + 1;

        if (elapsedDays * 3 < totalDays) {
            return new RefundQuote(paidAmount * 2 / 3, RefundRule.BEFORE_ONE_THIRD);
        }
        if (elapsedDays * 2 < totalDays) {
            return new RefundQuote(paidAmount / 2, RefundRule.BEFORE_HALF);
        }
        return new RefundQuote(0, RefundRule.AFTER_HALF);
    }
}
