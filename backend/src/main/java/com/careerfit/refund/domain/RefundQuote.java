package com.careerfit.refund.domain;

/**
 * 환불 계산 결과.
 *
 * @param amount 돌려줄 금액 (원). 0이면 환불할 수 없다
 * @param rule   적용한 환불 규정
 */
public record RefundQuote(long amount, RefundRule rule) {

    public boolean isRefundable() {
        return amount > 0;
    }
}
